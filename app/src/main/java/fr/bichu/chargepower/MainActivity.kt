package fr.bichu.chargepower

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
    private lateinit var timeToEightyPercent: TextView
    private lateinit var debugInfo: TextView
    private lateinit var glowArc: GlowArcView
    private var isCharging = false
    private var rotationAnimator: ObjectAnimator? = null
    private var brightnessAnimator: ObjectAnimator? = null
    
    private val handler = Handler(Looper.getMainLooper())
    private val updateRunnable = object : Runnable {
        override fun run() {
            updateBatteryInfo()
            handler.postDelayed(this, 1000) // Refresh every second
        }
    }
    
    private val bubbleRunnable = object : Runnable {
        override fun run() {
            if (isCharging) {
                createBubble()
                handler.postDelayed(this, Random.nextLong(200, 600)) // Random bubbles
            }
        }
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Make the status bar transparent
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
        timeToEightyPercent = findViewById(R.id.timeToEightyPercent)
        debugInfo = findViewById(R.id.debugInfo)
        glowArc = findViewById(R.id.glowArc)
        
        // Tap on time remaining to show/hide debug info
        timeToEightyPercent.setOnClickListener {
            if (debugInfo.visibility == View.VISIBLE) {
                debugInfo.visibility = View.GONE
            } else {
                debugInfo.visibility = View.VISIBLE
            }
        }
        
        // Check initial charging state and configure the UI
        checkInitialChargingState()
        
        // Start updates
        handler.post(updateRunnable)
    }
    
    override fun onResume() {
        super.onResume()
        debugInfo.visibility = View.GONE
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
        
        // Random size between 20dp and 60dp
        val sizeDp = Random.nextInt(20, 60)
        val sizePx = (sizeDp * resources.displayMetrics.density).toInt()
        
        val params = FrameLayout.LayoutParams(sizePx, sizePx)
        bubble.layoutParams = params
        
        // Random X position across the full width
        val screenWidth = resources.displayMetrics.widthPixels
        val randomX = Random.nextInt(0, screenWidth - sizePx)
        bubble.x = randomX.toFloat()
        
        // Start at the bottom of the screen (just below the visible edge)
        val screenHeight = resources.displayMetrics.heightPixels
        bubble.y = screenHeight.toFloat()
        
        bubblesContainer.addView(bubble)
        
        // Animate upward - larger bubbles rise faster
        val destinationY = -sizePx.toFloat()
        val duration = (8000 - (sizeDp - 20) * 75).toLong() // Larger = faster, but globally slower
        
        val animatorY = ObjectAnimator.ofFloat(bubble, "y", screenHeight.toFloat(), destinationY)
        animatorY.duration = duration
        animatorY.interpolator = android.view.animation.LinearInterpolator()
        
        // Slight horizontal drift for a natural movement
        val wobbleX = Random.nextInt(-80, 80).toFloat()
        val finalX = randomX.toFloat() + wobbleX
        val animatorX = ObjectAnimator.ofFloat(bubble, "x", randomX.toFloat(), finalX)
        animatorX.duration = duration
        animatorX.interpolator = android.view.animation.LinearInterpolator()
        
        // Fade in at start, then fade out at the end
        bubble.alpha = 0f
        val animatorAlpha = ObjectAnimator.ofFloat(bubble, "alpha", 0f, 0.6f, 0.6f, 0f)
        animatorAlpha.duration = duration
        
        val animatorSet = AnimatorSet()
        animatorSet.playTogether(animatorY, animatorX, animatorAlpha)
        animatorSet.start()
        
        // Remove the bubble after the animation
        handler.postDelayed({
            bubblesContainer.removeView(bubble)
        }, duration + 100)
    }
    
    private fun checkInitialChargingState() {
        // Check battery state on startup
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
        // Green background
        mainContainer.setBackgroundResource(R.drawable.green_radial_gradient)
        // Circle with yellow-orange ring
        powerCircle.setBackgroundResource(R.drawable.circle_background_charging)
        // Show power, hide ❌
        powerDisplay.visibility = View.VISIBLE
        crossIcon.visibility = View.GONE
        // Show time remaining, hide debug by default
        timeToEightyPercent.visibility = View.VISIBLE
        debugInfo.visibility = View.GONE
        
        // Show and animate the glow arc
        glowArc.visibility = View.VISIBLE
        startGlowAnimation()
    }
    
    private fun stopBubbles() {
        isCharging = false
        handler.removeCallbacks(bubbleRunnable)
        // Clear existing bubbles
        bubblesContainer.removeAllViews()
        // Gray background
        mainContainer.setBackgroundResource(R.drawable.gray_radial_gradient)
        // Circle with gray ring
        powerCircle.setBackgroundResource(R.drawable.circle_background)
        // Hide power, show ❌
        powerDisplay.visibility = View.GONE
        crossIcon.visibility = View.VISIBLE
        // Hide time remaining and debug
        timeToEightyPercent.visibility = View.GONE
        debugInfo.visibility = View.GONE
        
        // Stop and hide the glow arc
        stopGlowAnimation()
        glowArc.visibility = View.GONE
    }
    
    private fun updateBatteryInfo() {
        // Get battery state
        val batteryStatus = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        
        batteryStatus?.let { intent ->
            // Get BatteryManager
            val batteryManager = getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            
            // Charging current in microamperes
            val current = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
            val currentInMilliAmps = current / 1000.0
            
            // Voltage in millivolts
            val voltage = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1)
            val voltageInVolts = voltage / 1000.0
            
            // Charging status
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val statusIsCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || 
                            status == BatteryManager.BATTERY_STATUS_FULL
            
            // Extra check: current must be positive to be charging
            // (negative current = battery discharging)
            val currentIsPositive = current > 0
            
            // Consider charging ONLY if both status AND current indicate it
            val newIsCharging = statusIsCharging && currentIsPositive
            
            // Start or stop bubbles based on charging state
            if (newIsCharging && !isCharging) {
                startBubbles()
            } else if (!newIsCharging && isCharging) {
                stopBubbles()
            }
            
            // Update power display (only when charging)
            if (newIsCharging) {
                val powerInWatts = Math.abs((currentInMilliAmps / 1000.0) * voltageInVolts)
                val roundedPower = Math.round(powerInWatts).toInt()
                powerTextView.text = roundedPower.toString()
                
                // Calculate time remaining to 80%
                val batteryLevel = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val batteryScale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                val batteryPercent = (batteryLevel.toFloat() / batteryScale.toFloat() * 100).toInt()
                
                // Get values for debug
                val batteryCapacity = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)

                val totalCapacity = (batteryCapacity / (batteryPercent / 100.0)).toInt()
                
                val targetCapacity = totalCapacity * 0.8
                val remainingCapacity = targetCapacity - batteryCapacity
                
                // Calculate estimated time in minutes for debug
                var estimatedMinutes = 0
                if (batteryCapacity > 0 && totalCapacity > 0 && currentInMilliAmps > 0 && remainingCapacity > 0) {
                    val timeInHours = remainingCapacity / (currentInMilliAmps * 1000)
                    estimatedMinutes = (timeInHours * 60).toInt()
                }
                
                // Show debug info
                debugInfo.text = "Battery: $batteryPercent%\n" +
                        "Current charge: ${batteryCapacity / 1000} mAh\n" +
                        "Max capacity: ${totalCapacity / 1000} mAh\n" +
                        "80% target: ${(targetCapacity / 1000).toInt()} mAh\n" +
                        "Remaining: ${(remainingCapacity / 1000).toInt()} mAh\n" +
                        "Current: ${currentInMilliAmps.toInt()} mA\n" +
                        "Estimated time: $estimatedMinutes min"
                
                if (batteryPercent >= 80) {
                    timeToEightyPercent.text = "✓"
                } else if (totalCapacity > 0 && remainingCapacity > 0 && currentInMilliAmps > 0) {
                    val timeInMinutes = (remainingCapacity / (currentInMilliAmps * 1000) * 60).toInt()
                    if (timeInMinutes < 60) {
                        timeToEightyPercent.text = "$timeInMinutes min to 80%"
                    } else {
                        val hours = timeInMinutes / 60
                        val minutes = timeInMinutes % 60
                        timeToEightyPercent.text = "${hours}h${minutes}min to 80%"
                    }
                } else {
                    timeToEightyPercent.text = "Calculating..."
                }
            }
        }
    }
    
    private fun startGlowAnimation() {
        // Continuous rotation animation of the arc (5 seconds per turn)
        rotationAnimator = ObjectAnimator.ofFloat(glowArc, "arcRotation", 0f, 360f)
        rotationAnimator?.apply {
            duration = 5000
            repeatCount = ObjectAnimator.INFINITE
            interpolator = android.view.animation.LinearInterpolator()
            start()
        }
        
        // Animate between yellow and white (2 second back-and-forth)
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
