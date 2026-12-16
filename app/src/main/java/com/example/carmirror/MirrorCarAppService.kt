package com.example.carmirror

import android.content.Intent
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.car.app.validation.HostValidator
import androidx.car.app.AppManager

class MirrorCarAppService : CarAppService() {
    // Debug only: accepts any host (needed for the Desktop Head Unit / sideloading).
    override fun createHostValidator(): HostValidator = HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
    override fun onCreateSession(): Session = MirrorSession()
}

class MirrorSession : Session() {
    override fun onCreateScreen(intent: Intent): Screen {
        carContext.getCarService(AppManager::class.java).setSurfaceCallback(object : SurfaceCallback {
            override fun onSurfaceAvailable(c: SurfaceContainer) {
                val s = c.surface ?: return
                MirrorBridge.onSurface(carContext, s, c.width, c.height, c.dpi)
            }

            override fun onSurfaceDestroyed(c: SurfaceContainer) {
                MirrorBridge.onSurfaceDestroyed()
            }

            override fun onClick(x: Float, y: Float) = MirrorBridge.onCarClick(x, y)
            override fun onScroll(distanceX: Float, distanceY: Float) =
                MirrorBridge.onCarScroll(distanceX, distanceY)

            override fun onFling(velocityX: Float, velocityY: Float) =
                MirrorBridge.onCarFling(velocityX, velocityY)
        })
        return MirrorScreen(carContext)
    }
}

class MirrorScreen(ctx: CarContext) : Screen(ctx) {
    override fun onGetTemplate(): Template {
        val actions = ActionStrip.Builder()
            .addAction(
                Action.Builder()
                    .setTitle("Back")
                    .setOnClickListener { MirrorBridge.goBackOnDisplay() }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setTitle("Home")
                    .setOnClickListener { MirrorBridge.goHomeOnDisplay() }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setTitle("Exit")
                    .setOnClickListener { carContext.finishCarApp() }
                    .build()
            )
            .build()
        // PAN lets the car host deliver scroll/fling events (swipes) to the surface callback.
        val mapActions = ActionStrip.Builder().addAction(Action.PAN).build()
        return NavigationTemplate.Builder()
            .setActionStrip(actions)
            .setMapActionStrip(mapActions)
            .build()
    }
}
