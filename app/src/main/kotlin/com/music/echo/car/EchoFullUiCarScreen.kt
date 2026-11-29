package com.music.echo.car

import android.app.Activity
import android.app.ActivityOptions
import android.app.Application
import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import androidx.car.app.AppManager
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.music.echo.MainActivity
import java.lang.ref.WeakReference

/**
 * Creates a VirtualDisplay backed by Android Auto's Surface and launches
 * Echo Music's normal MainActivity onto that display so the exact phone UI
 * appears on the car head unit with full touch/scroll forwarding.
 */
class EchoFullUiCarScreen(
    carContext: CarContext,
    sessionLifecycleOwner: LifecycleOwner
) : Screen(carContext) {

    private var virtualDisplay: VirtualDisplay? = null
    private var virtualDisplayId: Int = -1
    private var hostedActivityRef: WeakReference<Activity>? = null

    private val mainHandler = Handler(Looper.getMainLooper())
    private var isScrolling = false
    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private var surfaceWidth = 1280
    private var surfaceHeight = 720

    private val application = carContext.applicationContext as Application

    private val scrollEndRunnable = Runnable {
        if (isScrolling) {
            dispatchTouchToActivity(MotionEvent.ACTION_UP, lastTouchX, lastTouchY)
            isScrolling = false
        }
    }

    private val activityCallbacks = object : Application.ActivityLifecycleCallbacks {
        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
            trackIfCarDisplay(activity)
        }

        override fun onActivityStarted(activity: Activity) {
            trackIfCarDisplay(activity)
        }

        override fun onActivityResumed(activity: Activity) {
            trackIfCarDisplay(activity)
        }

        override fun onActivityPaused(activity: Activity) {}
        override fun onActivityStopped(activity: Activity) {}
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}

        override fun onActivityDestroyed(activity: Activity) {
            if (hostedActivityRef?.get() === activity) {
                hostedActivityRef = null
            }
        }
    }

    private fun trackIfCarDisplay(activity: Activity) {
        val currentDisplayId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            activity.display?.displayId ?: -1
        } else {
            @Suppress("DEPRECATION")
            activity.windowManager.defaultDisplay.displayId
        }
        if (virtualDisplayId != -1 && currentDisplayId == virtualDisplayId) {
            hostedActivityRef = WeakReference(activity)
        }
    }

    private val surfaceCallback = object : SurfaceCallback {
        override fun onSurfaceAvailable(container: SurfaceContainer) {
            val surface = container.surface ?: return
            surfaceWidth = container.width.coerceAtLeast(1)
            surfaceHeight = container.height.coerceAtLeast(1)
            val targetDpi = container.dpi.coerceAtLeast(160)

            releaseDisplay()

            val dm = carContext.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
            val flags = DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY or
                DisplayManager.VIRTUAL_DISPLAY_FLAG_PUBLIC

            virtualDisplay = dm.createVirtualDisplay(
                "EchoMusicCarVirtualDisplay",
                surfaceWidth,
                surfaceHeight,
                targetDpi,
                surface,
                flags
            )

            val display = virtualDisplay?.display ?: return
            virtualDisplayId = display.displayId

            launchMainActivityOnDisplay(virtualDisplayId)
        }

        override fun onClick(x: Float, y: Float) {
            mainHandler.removeCallbacks(scrollEndRunnable)
            if (isScrolling) {
                dispatchTouchToActivity(MotionEvent.ACTION_UP, lastTouchX, lastTouchY)
                isScrolling = false
            }
            dispatchTouchToActivity(MotionEvent.ACTION_DOWN, x, y)
            dispatchTouchToActivity(MotionEvent.ACTION_UP, x, y)
        }

        override fun onScroll(distanceX: Float, distanceY: Float) {
            mainHandler.removeCallbacks(scrollEndRunnable)
            if (!isScrolling) {
                isScrolling = true
                lastTouchX = surfaceWidth / 2f
                lastTouchY = surfaceHeight / 2f
                dispatchTouchToActivity(MotionEvent.ACTION_DOWN, lastTouchX, lastTouchY)
            }
            lastTouchX = (lastTouchX - distanceX).coerceIn(0f, surfaceWidth.toFloat())
            lastTouchY = (lastTouchY - distanceY).coerceIn(0f, surfaceHeight.toFloat())
            dispatchTouchToActivity(MotionEvent.ACTION_MOVE, lastTouchX, lastTouchY)
            mainHandler.postDelayed(scrollEndRunnable, 140L)
        }

        override fun onFling(velocityX: Float, velocityY: Float) {
            mainHandler.removeCallbacks(scrollEndRunnable)
            if (isScrolling) {
                dispatchTouchToActivity(MotionEvent.ACTION_UP, lastTouchX, lastTouchY)
                isScrolling = false
            }
        }

        override fun onSurfaceDestroyed(container: SurfaceContainer) {
            mainHandler.removeCallbacks(scrollEndRunnable)
            releaseDisplay()
        }
    }

    init {
        application.registerActivityLifecycleCallbacks(activityCallbacks)

        sessionLifecycleOwner.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                application.unregisterActivityLifecycleCallbacks(activityCallbacks)
                releaseDisplay()
            }
        })

        carContext.getCarService(AppManager::class.java)
            .setSurfaceCallback(surfaceCallback)
    }

    private fun launchMainActivityOnDisplay(displayId: Int) {
        val intent = Intent(carContext, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_MULTIPLE_TASK or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            )
            putExtra("from_android_auto", true)
        }
        val options = ActivityOptions.makeBasic().apply {
            setLaunchDisplayId(displayId)
        }
        carContext.startActivity(intent, options.toBundle())
    }

    private fun dispatchTouchToActivity(action: Int, x: Float, y: Float) {
        lastTouchX = x
        lastTouchY = y
        val activity = hostedActivityRef?.get() ?: return
        val now = SystemClock.uptimeMillis()
        val event = MotionEvent.obtain(now, now, action, x, y, 0)
        activity.runOnUiThread {
            activity.window?.superDispatchTouchEvent(event)
            event.recycle()
        }
    }

    private fun releaseDisplay() {
        hostedActivityRef?.get()?.finish()
        hostedActivityRef = null
        virtualDisplayId = -1
        virtualDisplay?.release()
        virtualDisplay = null
    }

    override fun onGetTemplate(): Template {
        return NavigationTemplate.Builder()
            .setActionStrip(
                ActionStrip.Builder()
                    .addAction(
                        Action.Builder()
                            .setTitle("Home")
                            .setOnClickListener {
                                if (virtualDisplayId != -1) {
                                    launchMainActivityOnDisplay(virtualDisplayId)
                                }
                            }
                            .build()
                    )
                    .addAction(Action.BACK)
                    .build()
            )
            .build()
    }
}
