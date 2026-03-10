package com.example.chargepower

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import kotlin.math.min

class GlowArcView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 12f
        strokeCap = Paint.Cap.ROUND
    }
    
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 20f
        strokeCap = Paint.Cap.ROUND
    }
    
    private val arcRect = RectF()
    var arcRotation = 0f
        set(value) {
            field = value % 360f
            invalidate()
        }
    
    var brightness = 1.0f // Varie entre 0.6 (jaune) et 1.0 (blanc)
        set(value) {
            field = value.coerceIn(0.6f, 1.0f)
            invalidate()
        }
    
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        
        val size = min(width, height).toFloat()
        val centerX = width / 2f
        val centerY = height / 2f
        
        // Position de l'arc sur un des cercles moyens (rayon ajusté)
        val radius = size / 2f - 60f
        val strokeRadius = radius
        
        arcRect.set(
            centerX - strokeRadius,
            centerY - strokeRadius,
            centerX + strokeRadius,
            centerY + strokeRadius
        )
        
        // Couleur qui varie entre jaune (brightness=0.6) et blanc (brightness=1.0)
        // Teinte fixe à 45° (jaune-orange)
        val saturation = 1.0f - brightness // Plus c'est brillant, moins c'est saturé (vers le blanc)
        val color = Color.HSVToColor(floatArrayOf(45f, saturation, 1f))
        
        // Halo brillant (plus large et semi-transparent)
        glowPaint.color = Color.argb(100, Color.red(color), Color.green(color), Color.blue(color))
        canvas.drawArc(arcRect, arcRotation - 10f, 50f, false, glowPaint)
        
        // Arc principal brillant (60° de longueur)
        paint.color = color
        canvas.drawArc(arcRect, arcRotation, 40f, false, paint)
    }
}
