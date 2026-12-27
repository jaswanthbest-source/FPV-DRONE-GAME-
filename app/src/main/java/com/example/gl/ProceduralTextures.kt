package com.example.gl

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.opengl.GLES30
import android.opengl.GLUtils
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Generates high-detail crisp RGBA foliage & bark textures procedurally at startup (zero network assets).
 */
object ProceduralTextures {

    /**
     * Generates a feathery evergreen cedar/pine needle spray texture with a dark central twig,
     * radiating woody sub-twigs, and hundreds of delicate individual needles with natural air gaps.
     * Mapped onto drooping tiered pine bough meshes with alpha discard for photo-real silhouettes!
     */
    fun createPineNeedleSprayTexture(): Int {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.TRANSPARENT)

        val rng = Random(20261227)
        val twigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(42, 34, 24)
            strokeCap = Paint.Cap.ROUND
            style = Paint.Style.STROKE
        }
        val needlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeCap = Paint.Cap.ROUND
            style = Paint.Style.STROKE
        }

        // Draw radiating sub-fronds starting from bottom-center trunk attachment (u=0.5, v=0.98) outward
        val originX = size * 0.5f
        val originY = size * 0.96f

        fun drawNeedleCluster(cx: Float, cy: Float, baseAngle: Float, len: Float, spread: Float, count: Int, bright: Float) {
            for (i in 0 until count) {
                val a = baseAngle + (rng.nextFloat() * 2f - 1f) * spread
                val nLen = len * (0.65f + rng.nextFloat() * 0.52f)
                val ex = cx + cos(a) * nLen
                val ey = cy + sin(a) * nLen
                // Crisp evergreen variation: dark interior pine to sunlit outer needle tips
                val r = ((28 + rng.nextInt(26)) * bright).toInt().coerceIn(0, 255)
                val g = ((68 + rng.nextInt(52)) * bright).toInt().coerceIn(0, 255)
                val b = ((26 + rng.nextInt(22)) * bright).toInt().coerceIn(0, 255)
                needlePaint.color = Color.argb(255, r, g, b)
                needlePaint.strokeWidth = 2.6f + rng.nextFloat() * 2.4f
                canvas.drawLine(cx, cy, ex, ey, needlePaint)
            }
        }

        // Main central woody spine + 11 layered side branches fanning into a classic drooping cedar bough
        val spineTipX = originX + (rng.nextFloat() - 0.5f) * 20f
        val spineTipY = size * 0.08f
        twigPaint.strokeWidth = 10f
        canvas.drawLine(originX, originY, spineTipX, spineTipY, twigPaint)

        val branchPairs = 10
        for (p in 0..branchPairs) {
            val t = p.toFloat() / branchPairs // 0 at base, 1 at tip
            val bx = originX + (spineTipX - originX) * t
            val by = originY + (spineTipY - originY) * t
            val reach = (1.0f - t * 0.68f) * size * 0.42f + 22f
            val brightness = 0.72f + t * 0.46f

            for (side in listOf(-1f, 1f)) {
                val angle = (-Math.PI * 0.5).toFloat() + side * (0.58f + (1f - t) * 0.52f + (rng.nextFloat() - 0.5f) * 0.14f)
                val tipX = bx + cos(angle) * reach
                val tipY = by + sin(angle) * reach

                twigPaint.strokeWidth = (5.5f * (1f - t * 0.55f)).coerceAtLeast(2.2f)
                canvas.drawLine(bx, by, tipX, tipY, twigPaint)

                // Populate dense delicate needle tufts along each sub-branch
                val tufts = (7 + ((1f - t) * 5).toInt())
                for (k in 1..tufts) {
                    val kt = k.toFloat() / tufts
                    val nx = bx + (tipX - bx) * kt
                    val ny = by + (tipY - by) * kt
                    val needleLen = (24f + rng.nextFloat() * 16f) * (0.72f + (1f - kt * 0.25f) * 0.35f)
                    val tuftBright = brightness * (0.76f + kt * 0.38f)
                    drawNeedleCluster(nx, ny, angle, needleLen, 1.15f, 9, tuftBright)
                }
            }
            // Extra needles along the central spine
            drawNeedleCluster(bx, by, (-Math.PI * 0.5).toFloat(), 28f, 1.3f, 8, brightness)
        }

        // Dense feathery tip crown needles
        drawNeedleCluster(spineTipX, spineTipY + 12f, (-Math.PI * 0.5).toFloat(), 36f, 1.25f, 18, 1.22f)

        val texIds = IntArray(1)
        GLES30.glGenTextures(1, texIds, 0)
        val texId = texIds[0]
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bmp, 0)
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
        bmp.recycle()
        return texId
    }
}
