LOCAL_PATH := $(call my-dir)

include $(CLEAR_VARS)
LOCAL_MODULE := launcher_js
LOCAL_SRC_FILES := js_jni.c js_host.c quickjs/quickjs.c quickjs/cutils.c quickjs/dtoa.c \
    quickjs/libregexp.c quickjs/libunicode.c
LOCAL_C_INCLUDES := $(LOCAL_PATH)/quickjs
LOCAL_CFLAGS := -O2 -D_GNU_SOURCE -DCONFIG_VERSION=\"2026-06-04\" -DNDEBUG
LOCAL_LDFLAGS := -Wl,-z,max-page-size=16384
LOCAL_LDLIBS := -lm
include $(BUILD_SHARED_LIBRARY)
