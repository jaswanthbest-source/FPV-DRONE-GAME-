package com.example.gl

import android.content.Context
import android.opengl.GLSurfaceView

/**
 * Hardware-accelerated OpenGL ES 3.0 surface hosting the 3D jungle FPV renderer.
 */
class JungleGLSurfaceView(
    context: Context,
    renderer: JungleRenderer
) : GLSurfaceView(context) {

    init {
        setEGLContextClientVersion(3)
        setEGLConfigChooser(8, 8, 8, 8, 24, 0)
        preserveEGLContextOnPause = true
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }
}
