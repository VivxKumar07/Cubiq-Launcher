#include <EGL/egl.h>
#include <android/log.h>
#include <android/native_window.h>
#include <android/native_window_jni.h>
#include <string.h>
#include <malloc.h>
#include <stdlib.h>
#include <dlfcn.h>
#include <stdbool.h>
#include <environ/environ.h>
#include <pthread.h>
#include "gl_bridge.h"
#include "egl_loader.h"

//
// Created by maks on 17.09.2022.
//

static const char* g_LogTag = "GLBridge";
static __thread gl_render_window_t* currentBundle;
static EGLDisplay g_EglDisplay;
static pthread_mutex_t windowLock = PTHREAD_MUTEX_INITIALIZER;
static ANativeWindow* pendingWindow;
static int appliedSwapInterval = -1;

bool gl_init() {
    dlsym_EGL();
    g_EglDisplay = eglGetDisplay_p(EGL_DEFAULT_DISPLAY);

    if (g_EglDisplay == EGL_NO_DISPLAY)
    {
        __android_log_print(ANDROID_LOG_ERROR, g_LogTag, "%s",
                            "eglGetDisplay_p(EGL_DEFAULT_DISPLAY) returned EGL_NO_DISPLAY");
        return false;
    }
    if (eglInitialize_p(g_EglDisplay, 0, 0) != EGL_TRUE)
    {
        __android_log_print(ANDROID_LOG_ERROR, g_LogTag, "eglInitialize_p() failed: %04x",
                            eglGetError_p());
        return false;
    }
    return true;
}

gl_render_window_t* gl_get_current() {
    return currentBundle;
}

static void gl4esi_get_display_dimensions(int* width, int* height) {
    if (currentBundle == NULL) goto zero;
    EGLSurface surface = currentBundle->surface;
    EGLBoolean result_width = eglQuerySurface_p(g_EglDisplay, surface, EGL_WIDTH, width);
    EGLBoolean result_height = eglQuerySurface_p(g_EglDisplay, surface, EGL_HEIGHT, height);
    if (!result_width || !result_height) goto zero;
    return;

    zero:
    *width = 0;
    *height = 0;
}

gl_render_window_t* gl_init_context(gl_render_window_t *share) {
    gl_render_window_t* bundle = malloc(sizeof(gl_render_window_t));
    memset(bundle, 0, sizeof(gl_render_window_t));
    EGLint egl_attributes[] = { EGL_BLUE_SIZE, 8,
                    EGL_GREEN_SIZE, 8,
                    EGL_RED_SIZE, 8,
                    EGL_ALPHA_SIZE, 8,
                    EGL_DEPTH_SIZE, 24,
                    EGL_SURFACE_TYPE,
                    EGL_WINDOW_BIT|EGL_PBUFFER_BIT,
                    EGL_RENDERABLE_TYPE,
                    EGL_OPENGL_ES2_BIT,
                    EGL_NONE
                    };
    EGLint num_configs = 0;

    if (eglChooseConfig_p(g_EglDisplay, egl_attributes, NULL, 0, &num_configs) != EGL_TRUE)
    {
        __android_log_print(ANDROID_LOG_ERROR, g_LogTag, "eglChooseConfig_p() failed: %04x",
                            eglGetError_p());
        free(bundle);
        return NULL;
    }

    if (num_configs == 0)
    {
        __android_log_print(ANDROID_LOG_ERROR, g_LogTag, "%s",
                            "eglChooseConfig_p() found no matching config");
        free(bundle);
        return NULL;
    }

    eglChooseConfig_p(g_EglDisplay, egl_attributes, &bundle->config, 1, &num_configs);
    eglGetConfigAttrib_p(g_EglDisplay, bundle->config, EGL_NATIVE_VISUAL_ID, &bundle->format);

    {
        EGLBoolean bindResult;

        if (!strncmp(getenv("POJAV_RENDERER"), "opengles3_desktopgl", 19))
        {
            printf("EGLBridge: Binding to OpenGL\n");
            bindResult = eglBindAPI_p(EGL_OPENGL_API);
        } else {
            printf("EGLBridge: Binding to OpenGL ES\n");
            bindResult = eglBindAPI_p(EGL_OPENGL_ES_API);
        }
        if (!bindResult) printf("EGLBridge: bind failed: %04x\n", eglGetError_p());
    }

    int libgl_es = strtol(getenv("LIBGL_ES"), NULL, 0);
    if (libgl_es < 0 || libgl_es > INT16_MAX) libgl_es = 2;
    const EGLint egl_context_attributes[] = { EGL_CONTEXT_CLIENT_VERSION, libgl_es, EGL_NONE };
    bundle->context = eglCreateContext_p(g_EglDisplay, bundle->config, share == NULL ? EGL_NO_CONTEXT : share->context, egl_context_attributes);

    if (bundle->context == EGL_NO_CONTEXT)
    {
        EGLint err = eglGetError_p();
        printf("EGLBridge: eglCreateContext_p() finished with error: %04x\n", err);
        __android_log_print(ANDROID_LOG_ERROR, g_LogTag, "eglCreateContext_p() finished with error: %04x", err);
        free(bundle);
        return NULL;
    }
    return bundle;
}

static ANativeWindow* take_pending_window(void) {
    pthread_mutex_lock(&windowLock);
    ANativeWindow* window = pendingWindow;
    pendingWindow = NULL;
    pthread_mutex_unlock(&windowLock);
    return window;
}

static void gl_swap_surface(gl_render_window_t* bundle, ANativeWindow* window) {
    eglMakeCurrent_p(g_EglDisplay, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT);
    if (bundle->surface != EGL_NO_SURFACE) {
        eglDestroySurface_p(g_EglDisplay, bundle->surface);
    }
    if (bundle->nativeSurface != NULL) {
        ANativeWindow_release(bundle->nativeSurface);
    }
    bundle->nativeSurface = NULL;
    bundle->surface = EGL_NO_SURFACE;

    if (window != NULL) {
        ANativeWindow_setBuffersGeometry(window, 0, 0, bundle->format);
        bundle->surface = eglCreateWindowSurface_p(g_EglDisplay, bundle->config, window, NULL);
        if (bundle->surface != EGL_NO_SURFACE) {
            bundle->nativeSurface = window;
        } else {
            __android_log_print(ANDROID_LOG_WARN, g_LogTag,
                                "Unable to attach replacement surface: %04x", eglGetError_p());
            ANativeWindow_release(window);
        }
    }

    if (bundle->surface == EGL_NO_SURFACE) {
        const EGLint attributes[] = {EGL_WIDTH, 1, EGL_HEIGHT, 1, EGL_NONE};
        bundle->surface = eglCreatePbufferSurface_p(g_EglDisplay, bundle->config, attributes);
    }
}

void gl_make_current(gl_render_window_t* bundle) {
    if (bundle == NULL) {
        if (eglMakeCurrent_p(g_EglDisplay, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT)) {
            currentBundle = NULL;
        }
        return;
    }

    if (pojav_environ->mainWindowBundle == NULL) {
        pojav_environ->mainWindowBundle = (basic_render_window_t*)bundle;
    }
    if (bundle->surface == EGL_NO_SURFACE) {
        ANativeWindow* window = (basic_render_window_t*)bundle == pojav_environ->mainWindowBundle
                ? take_pending_window() : NULL;
        gl_swap_surface(bundle, window);
    }

    if (eglMakeCurrent_p(g_EglDisplay, bundle->surface, bundle->surface, bundle->context)) {
        currentBundle = bundle;
    } else {
        __android_log_print(ANDROID_LOG_ERROR, g_LogTag, "eglMakeCurrent failed: %04x", eglGetError_p());
    }
}

void gl_swap_buffers() {
    gl_render_window_t* bundle = currentBundle;
    if (bundle == NULL) return;

    if ((basic_render_window_t*)bundle == pojav_environ->mainWindowBundle) {
        ANativeWindow* window = take_pending_window();
        if (window != NULL) {
            gl_swap_surface(bundle, window);
            if (eglMakeCurrent_p(g_EglDisplay, bundle->surface, bundle->surface, bundle->context) &&
                appliedSwapInterval >= 0) {
                eglSwapInterval_p(g_EglDisplay, appliedSwapInterval);
            }
        }
    }

    if (bundle->nativeSurface == NULL || eglSwapBuffers_p(g_EglDisplay, bundle->surface)) return;
    EGLint error = eglGetError_p();
    if (error == EGL_BAD_SURFACE || error == EGL_BAD_NATIVE_WINDOW) {
        // A surface published during this swap remains queued for the next frame.
        gl_swap_surface(bundle, NULL);
        eglMakeCurrent_p(g_EglDisplay, bundle->surface, bundle->surface, bundle->context);
    }
}

void gl_setup_window() {
    ANativeWindow* window = pojav_environ->pojavWindow;
    if (window == NULL) return;
    ANativeWindow_acquire(window);

    pthread_mutex_lock(&windowLock);
    if (pendingWindow != NULL) ANativeWindow_release(pendingWindow);
    pendingWindow = window;
    pthread_mutex_unlock(&windowLock);
}

void gl_swap_interval(int swapInterval) {
    appliedSwapInterval = swapInterval;
    eglSwapInterval_p(g_EglDisplay, swapInterval);
}

JNIEXPORT void JNICALL
Java_org_lwjgl_opengl_PojavRendererInit_nativeInitGl4esInternals(JNIEnv *env, jclass clazz,
                                                            jobject function_provider) {
    __android_log_print(ANDROID_LOG_INFO, g_LogTag, "GL4ES internals initializing...");
    jclass funcProviderClass = (*env)->GetObjectClass(env, function_provider);
    jmethodID method_getFunctionAddress = (*env)->GetMethodID(env, funcProviderClass, "getFunctionAddress", "(Ljava/lang/CharSequence;)J");
#define GETSYM(N) ((*env)->CallLongMethod(env, function_provider, method_getFunctionAddress, (*env)->NewStringUTF(env, N)));

    void (*set_getmainfbsize)(void (*new_getMainFBSize)(int* width, int* height)) = (void*)GETSYM("set_getmainfbsize");
    if(set_getmainfbsize != NULL) {
        __android_log_print(ANDROID_LOG_INFO, g_LogTag, "GL4ES internals initialized dimension callback");
        set_getmainfbsize(gl4esi_get_display_dimensions);
    }

#undef GETSYM
}

