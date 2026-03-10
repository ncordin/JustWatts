package com.example.chargepower

import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.WindowManager
import android.view.animation.AnimationUtils
import android.widget.TextView
import android.widget.FrameLayout
import android.widget.ImageView
import android.animation.ObjectAnimator
import android.animation.AnimatorSet
import android.view.animation.AccelerateInterpolator
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlin.random.Random

class MainActivity : AppCompatActivity() {
    
    private lateinit var powerTextView: TextView
    private lateinit var bubblesContainer: FrameLayout
    private lateinit var mainContainer: androidx.constraintlayout.widget.ConstraintLayout
    private lateinit var powerCircle: androidx.constraintlayout.widget.ConstraintLayout
    private lateinit var powerDisplay: View
    private lateinit var crossIcon: TextView
    private lateinit var glowArc: GlowArcView
    private var isCharging = false
    private var rotationAnimator: ObjectAnimator? = null
    private var brightnessAnimator: ObjectAnimator? = null
    
    private val handler = Handler(Looper.getMainLooper())
    private val updateRunnable = object : Runnable {
        override fun run() {
            updateBatteryInfo()
            handler.postDelayed(this, 1000) // Actualisation toutes les secondes
        }
    }
    
    private val bubbleRunnable = object : Runnable {
        override fun run() {
            if (isCharging) {
                createBubble()
                handler.postDelayed(this, Random.nextLong(200, 600)) // Bulles aléatoires
            }
        }
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Rendre la barre de statut transparente
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.setFlags(
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        )
        
        setContentView(R.layout.activity_main)
        
        powerTextView = findViewById(R.id.powerTextView)
        bubblesContainer = findViewById(R.id.bubblesContainer)
        mainContainer = findViewById(R.id.mainContainer)
        powerCircle = findViewById(R.id.powerCircle)
        powerDisplay = findViewById(R.id.powerDisplay)
        crossIcon = findViewById(R.id.crossIcon)
        glowArc = findViewById(R.id.glowArc)
        
        // Vérifier l'état initial de charge et configurer l'interface
        checkInitialChargingState()
        
        // Démarrer les mises à jour
        handler.post(updateRunnable)
    }
    
    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(updateRunnable)
        handler.removeCallbacks(bubbleRunnable)
        rotationAnimator?.cancel()
        brightnessAnimator?.cancel()
    }
    
    private fun createBubble() {
        val bubble = ImageView(this)
        bubble.setImageResource(R.drawable.bubble)
        
        // Taille aléatoire entre 20dp et 60dp
        val sizeDp = Random.nextInt(20, 60)
        val sizePx = (sizeDp * resources.displayMetrics.density).toInt()
        
        val params = FrameLayout.LayoutParams(sizePx, sizePx)
        bubble.layoutParams = params
        
        // Position X aléatoire sur toute la largeur
        val screenWidth = resources.displayMetrics.widthPixels
        val randomX = Random.nextInt(0, screenWidth - sizePx)
        bubble.x = randomX.toFloat()
        
        // Départ en bas de l'écran (juste en dessous du bord visible)
        val screenHeight = resources.displayMetrics.heightPixels
        bubble.y = screenHeight.toFloat()
        
        bubblesContainer.addView(bubble)
        
        // Animation vers le haut - les grosses bulles montent plus vite
        val destinationY = -sizePx.toFloat()
        val duration = (8000 - (sizeDp - 20) * 75).toLong() // Plus grosse = plus rapide, mais plus lent globalement
        
        val animatorY = ObjectAnimator.ofFloat(bubble, "y", screenHeight.toFloat(), destinationY)
        animatorY.duration = duration
        animatorY.interpolator = android.view.animation.LinearInterpolator()
        
        // Légère variation horizontale pour un mouvement naturel
        val wobbleX = Random.nextInt(-80, 80).toFloat()
        val finalX = randomX.toFloat() + wobbleX
        val animatorX = ObjectAnimator.ofFloat(bubble, "x", randomX.toFloat(), finalX)
        animatorX.duration = duration
        animatorX.interpolator = android.view.animation.LinearInterpolator()
        
        // Fade in au début puis fade out vers la fin
        bubble.alpha = 0f
        val animatorAlpha = ObjectAnimator.ofFloat(bubble, "alpha", 0f, 0.6f, 0.6f, 0f)
        animatorAlpha.duration = duration
        
        val animatorSet = AnimatorSet()
        animatorSet.playTogether(animatorY, animatorX, animatorAlpha)
        animatorSet.start()
        
        // Supprimer la bulle après l'animation
        handler.postDelayed({
            bubblesContainer.removeView(bubble)
        }, duration + 100)
    }
    
    private fun checkInitialChargingState() {
        // Vérifier l'état de la batterie au démarrage
        val batteryStatus = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        
        batteryStatus?.let { intent ->
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val currentlyCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || 
                                  status == BatteryManager.BATTERY_STATUS_FULL
            
            if (currentlyCharging) {
                startBubbles()
            } else {
                stopBubbles()
            }
        }
    }
    
    private fun startBubbles() {
        isCharging = true
        handler.post(bubbleRunnable)
        // Fond vert
        mainContainer.setBackgroundResource(R.drawable.green_radial_gradient)
        // Cercle avec anneau jaune-orange
        powerCircle.setBackgroundResource(R.drawable.circle_background_charging)
        // Afficher la puissance, masquer le ❌
        powerDisplay.visibility = View.VISIBLE
        crossIcon.visibility = View.GONE
        
        // Afficher et animer l'arc lumineux
        glowArc.visibility = View.VISIBLE
        startGlowAnimation()
    }
    
    private fun stopBubbles() {
        isCharging = false
        handler.removeCallbacks(bubbleRunnable)
        // Nettoyer les bulles existantes
        bubblesContainer.removeAllViews()
        // Fond gris
        mainContainer.setBackgroundResource(R.drawable.gray_radial_gradient)
        // Cercle avec anneau gris
        powerCircle.setBackgroundResource(R.drawable.circle_background)
        // Masquer la puissance, afficher le ❌
        powerDisplay.visibility = View.GONE
        crossIcon.visibility = View.VISIBLE
        
        // Arrêter et masquer l'arc lumineux
        stopGlowAnimation()
        glowArc.visibility = View.GONE
    }
    
    private fun updateBatteryInfo() {
        // Récupérer l'état de la batterie
        val batteryStatus = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        
        batteryStatus?.let { intent ->
            // Récupérer le BatteryManager
            val batteryManager = getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            
            // Courant de charge en microampères
            val current = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
            val currentInMilliAmps = current / 1000.0
            
            // Voltage en millivolts
            val voltage = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1)
            val voltageInVolts = voltage / 1000.0
            
            // Statut de charge
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val statusIsCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || 
                            status == BatteryManager.BATTERY_STATUS_FULL
            
            // Vérification supplémentaire : le courant doit être positif pour être en charge
            // (courant négatif = décharge de la batterie)
            val currentIsPositive = current > 0
            
            // On considère qu'on charge SEULEMENT si le statut ET le courant l'indiquent
            val newIsCharging = statusIsCharging && currentIsPositive
            
            // Démarrer ou arrêter les bulles selon l'état de charge
            if (newIsCharging && !isCharging) {
                startBubbles()
            } else if (!newIsCharging && isCharging) {
                stopBubbles()
            }
            
            // Mise à jour de l'affichage de la puissance (seulement si en charge)
            if (newIsCharging) {
                val powerInWatts = Math.abs((currentInMilliAmps / 1000.0) * voltageInVolts)
                val roundedPower = Math.round(powerInWatts).toInt()
                powerTextView.text = roundedPower.toString()
            }
        }
    }
    
    private fun startGlowAnimation() {
        // Animation de rotation continue de l'arc (5 secondes par tour)
        rotationAnimator = ObjectAnimator.ofFloat(glowArc, "arcRotation", 0f, 360f)
        rotationAnimator?.apply {
            duration = 5000
            repeatCount = ObjectAnimator.INFINITE
            interpolator = android.view.animation.LinearInterpolator()
            start()
        }
        
        // Animation entre jaune et blanc (2 secondes aller-retour)
        brightnessAnimator = ObjectAnimator.ofFloat(glowArc, "brightness", 0.6f, 1.0f, 0.6f)
        brightnessAnimator?.apply {
            duration = 2000
            repeatCount = ObjectAnimator.INFINITE
            interpolator = AccelerateInterpolator()
            start()
        }
    }
    
    private fun stopGlowAnimation() {
        rotationAnimator?.cancel()
        brightnessAnimator?.cancel()
        rotationAnimator = null
        brightnessAnimator = null
    }
}
