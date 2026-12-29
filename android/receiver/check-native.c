// Exercise the production audio callback with one local FFmpeg test frame.
#include "receiver.c"
JNIEXPORT void JNICALL METHOD(playSample)(JNIEnv *e,jobject obj,jlong handle,jbyteArray source){
    audio_decode_struct f={0};
    f.ct=2;
    f.data_len=(*e)->GetArrayLength(e,source);
    f.data=(unsigned char*)(*e)->GetByteArrayElements(e,source,NULL);
    audio((void*)(uintptr_t)handle,NULL,&f);
    (*e)->ReleaseByteArrayElements(e,source,(jbyte*)f.data,JNI_ABORT);
}
