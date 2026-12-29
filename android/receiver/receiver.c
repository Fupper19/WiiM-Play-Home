// SPDX-License-Identifier: GPL-3.0-or-later
// Android audio sink for the unmodified UxPlay receiver library.
#include <jni.h>
#include <stdbool.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <pthread.h>
#include <libavcodec/avcodec.h>
#include <libavutil/samplefmt.h>
#include "raop.h"
#include "dnssdint.h"

typedef struct { unsigned char bytes[900]; int len; } Txt;
typedef struct { Txt audio, air; } Services;
typedef struct {
    JavaVM *vm;
    jobject java;
    jmethodID send;
    raop_t *server;
    dnssd_t *service;
    AVCodecContext *decoder;
    AVFrame *frame;
    pthread_mutex_t lock;
} Sink;

// Android NsdManager publishes these exact same TXT records that UxPlay returns in /info.
void *dnssd_private_init(dnssd_t *d,int *error){return calloc(1,sizeof(Services));}
void dnssd_private_destroy(void *p){free(p);}
void dnssd_private_unregister(void *p){}
const char *dnssd_get_raop_txt(dnssd_t *d,int *n){
    Services *s=d->dnssd_private; *n=s->audio.len; return (const char*)s->audio.bytes;
}
const char *dnssd_get_airplay_txt(dnssd_t *d,int *n){
    Services *s=d->dnssd_private; *n=s->air.len; return (const char*)s->air.bytes;
}
static void put(Txt *t,const char *k,const char *v){
    char buf[256]; int n=snprintf(buf,sizeof buf,"%s=%s",k,v);
    if(n<=0||n>255||t->len+1+n>sizeof(t->bytes)) return;
    t->bytes[t->len++]=n; memcpy(t->bytes+t->len,buf,n); t->len+=n;
}
static void records(dnssd_t *d,const char *id){
    Services *s=d->dnssd_private;
    Txt *a=&s->audio,*b=&s->air;
    char features[40];snprintf(features,sizeof features,"0x%X,0x%X",d->features1,d->features2);
    put(a,"txtvers",RAOP_TXTVERS);put(a,"ch",RAOP_CH);put(a,"cn","1");put(a,"et",RAOP_ET);
    put(a,"da",RAOP_DA);put(a,"vv",RAOP_VV);put(a,"ft",features);put(a,"am",GLOBAL_MODEL);
    put(a,"md",RAOP_MD);put(a,"rhd",RAOP_RHD);put(a,"pw","false");put(a,"sf",RAOP_SF);
    put(a,"sr",RAOP_SR);put(a,"ss",RAOP_SS);put(a,"sv",RAOP_SV);put(a,"tp",RAOP_TP);
    put(a,"vs",RAOP_VS);put(a,"vn",RAOP_VN);put(a,"pk",d->pk);
    put(b,"deviceid",id);put(b,"features",features);put(b,"model",GLOBAL_MODEL);
    put(b,"pw","false");put(b,"flags","0x4");put(b,"srcvers",AIRPLAY_SRCVERS);
    put(b,"vv",AIRPLAY_VV);put(b,"pk",d->pk);put(b,"pi",AIRPLAY_PI);
}
static jbyteArray bytes(JNIEnv *e,const void *ptr,int size){
    jbyteArray a=(*e)->NewByteArray(e,size);
    if(a&&size)(*e)->SetByteArrayRegion(e,a,0,size,ptr);
    return a;
}
static void event(Sink *s,int kind,const void *data,int n,float arg){
    if(n<0||n>5*1024*1024||(n&&!data))return;
    JNIEnv *e=NULL;
    bool attach=(*s->vm)->GetEnv(s->vm,(void**)&e,JNI_VERSION_1_6)==JNI_EDETACHED;
    if(attach&&(*s->vm)->AttachCurrentThread(s->vm,&e,NULL)!=JNI_OK)return;
    if(!e)return;
    jbyteArray b=n?bytes(e,data,n):NULL;
    if(!(*e)->ExceptionCheck(e))(*e)->CallVoidMethod(e,s->java,s->send,kind,b,arg);
    if((*e)->ExceptionCheck(e))(*e)->ExceptionClear(e);
    if(b)(*e)->DeleteLocalRef(e,b);
    if(attach)(*s->vm)->DetachCurrentThread(s->vm);
}
static int decoder(Sink *s){
    // UxPlay ALAC magic cookie for 352 samples, 16-bit stereo at 44.1 kHz.
    static const unsigned char cookie[]={0,0,0,36,'a','l','a','c',0,0,0,0,0,0,1,96,0,16,40,10,14,2,0,255,0,0,0,0,0,0,0,0,0,0,172,68};
    const AVCodec *codec=avcodec_find_decoder(AV_CODEC_ID_ALAC);
    s->decoder=avcodec_alloc_context3(codec); s->frame=av_frame_alloc();
    if(!codec||!s->decoder||!s->frame)return -1;
    s->decoder->extradata=av_mallocz(sizeof cookie+AV_INPUT_BUFFER_PADDING_SIZE);
    if(!s->decoder->extradata)return -1;
    memcpy(s->decoder->extradata,cookie,sizeof cookie);
    s->decoder->extradata_size=sizeof cookie;
    s->decoder->sample_rate=44100;
    av_channel_layout_default(&s->decoder->ch_layout,2);
    return avcodec_open2(s->decoder,codec,NULL);
}
static void audio(void *ctx,raop_ntp_t *ntp,audio_decode_struct *in){
    Sink *s=ctx;
    if(in->ct!=2||in->data_len<=0||in->data_len>65536)return;
    pthread_mutex_lock(&s->lock);
    AVPacket *pkt=av_packet_alloc();
    if(pkt&&av_new_packet(pkt,in->data_len)>=0){
        memcpy(pkt->data,in->data,in->data_len);
        if(avcodec_send_packet(s->decoder,pkt)==0){
            AVFrame *f=s->frame;
            while(avcodec_receive_frame(s->decoder,f)==0){
                if(f->format==AV_SAMPLE_FMT_S16P&&f->ch_layout.nb_channels==2&&f->nb_samples<=352){
                    int16_t pcm[704];
                    for(int i=0;i<f->nb_samples;i++)for(int j=0;j<2;j++)pcm[2*i+j]=((int16_t*)f->data[j])[i];
                    event(s,1,pcm,4*f->nb_samples,0);
                }
                av_frame_unref(f);
            }
        }
    }
    av_packet_free(&pkt);
    pthread_mutex_unlock(&s->lock);
}
static void vol(void *s,float v){event(s,2,NULL,0,v);}
static double initial(void *s){return -15.0;}
static void metadata(void *s,const void *data,int n){event(s,3,data,n,0);}
static void cover(void *s,const void *data,int n){event(s,4,data,n,0);}
static void reset(void *s){event(s,5,NULL,0,0);}
static void flush(void *s){event(s,6,NULL,0,0);}
static void noop(void *s){}
static void video(void *s,raop_ntp_t *ntp,video_decode_struct *in){}
static void video_reset(void *s,reset_type_t r){reset(s);}
static int no_screen(void *s,video_codec_t codec,unsigned short sw,unsigned short sh,unsigned short x,unsigned short y,unsigned short w,unsigned short h){
    event(s,7,NULL,0,8);return -1;
}
static void conn_reset(void *s,int reason){reset(s);}
static void format(void *s,unsigned char *ct,unsigned short *spf,bool *screen,bool *media,uint64_t *fmt){
    event(s,7,NULL,0,*ct);
}
static void close_sink(JNIEnv *e,Sink *s){
    if(!s)return;
    if(s->server)raop_destroy(s->server);
    if(s->service)dnssd_destroy(s->service);
    avcodec_free_context(&s->decoder);av_frame_free(&s->frame);
    if(s->java)(*e)->DeleteGlobalRef(e,s->java);
    pthread_mutex_destroy(&s->lock);free(s);
}
#define METHOD(fn) Java_dk_hduus_homeaudio_AirReceiver_##fn
JNIEXPORT void JNICALL METHOD(closeNative)(JNIEnv *e,jobject obj,jlong handle){close_sink(e,(Sink*)(uintptr_t)handle);}
JNIEXPORT jlong JNICALL METHOD(openNative)(JNIEnv *e,jobject obj,jbyteArray mac,jstring keyfile){
    if((*e)->GetArrayLength(e,mac)!=6)return 0;
    unsigned char hw[6];(*e)->GetByteArrayRegion(e,mac,0,6,(jbyte*)hw);
    char id[18];snprintf(id,sizeof id,"%02X:%02X:%02X:%02X:%02X:%02X",hw[0],hw[1],hw[2],hw[3],hw[4],hw[5]);
    Sink *s=calloc(1,sizeof *s);if(!s)return 0;
    pthread_mutex_init(&s->lock,NULL);
    (*e)->GetJavaVM(e,&s->vm);s->java=(*e)->NewGlobalRef(e,obj);
    jclass cl=(*e)->GetObjectClass(e,obj);s->send=(*e)->GetMethodID(e,cl,"onEvent","(I[BF)V");
    int error=0; const char *name="Home Audio Player TV";
    if(!s->send||decoder(s)<0)goto fail;
    ntp_global_init();
    s->service=dnssd_init(name,strlen(name),(char*)hw,6,0,&error);
    if(!s->service)goto fail;
    for(int bit=0;bit<=7;bit++) if(bit!=2&&bit!=6)dnssd_set_airplay_features(s->service,bit,0);
    dnssd_set_airplay_features(s->service,13,0);
    raop_callbacks_t cb={0};
    cb.cls=s;cb.audio_process=audio;cb.video_process=video;cb.audio_set_volume=vol;
    cb.audio_get_format=format;cb.audio_set_client_volume=initial;cb.audio_flush=flush;
    cb.audio_set_coverart=cover;cb.audio_stop_coverart_rendering=reset;cb.audio_set_metadata=metadata;
    cb.video_set_codec_and_size=no_screen;cb.conn_reset=conn_reset;cb.video_pause=noop;cb.video_resume=noop;cb.conn_feedback=noop;cb.video_reset=video_reset;cb.video_flush=noop;
    s->server=raop_init(&cb);if(!s->server)goto fail;
    const char *path=(*e)->GetStringUTFChars(e,keyfile,NULL);
    int rc=raop_init2(s->server,0,id,path);
    (*e)->ReleaseStringUTFChars(e,keyfile,path);
    if(rc){s->server=NULL;goto fail;}
    raop_set_dnssd(s->server,s->service);records(s->service,id);
    unsigned short port=0;
    if(raop_start_httpd(s->server,&port)!=1||!port)goto fail;
    raop_set_port(s->server,port);
    Services *txt=s->service->dnssd_private;
    event(s,8,txt->audio.bytes,txt->audio.len,port);
    event(s,9,txt->air.bytes,txt->air.len,port);
    return (jlong)(uintptr_t)s;
fail:
    close_sink(e,s);return 0;
}
