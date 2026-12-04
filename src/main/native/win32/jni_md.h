#ifndef _JAVASOFT_JNI_MD_H_
#define _JAVASOFT_JNI_MD_H_

// MinGW 交叉编译用的 win32 JNI 平台头 Linux JDK 不带这一份
// Windows 宿主机上直接用 JDK 自带的 include/win32/jni_md.h

#define JNIEXPORT __declspec(dllexport)
#define JNIIMPORT __declspec(dllimport)
#define JNICALL __stdcall

typedef int jint;
typedef long long jlong;
typedef signed char jbyte;

#endif
