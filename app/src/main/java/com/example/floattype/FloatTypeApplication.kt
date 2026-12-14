package com.example.floattype

import android.app.Application
import com.example.floattype.state.TypingSessionCoordinator

class FloatTypeApplication : Application() {
  lateinit var coordinator: TypingSessionCoordinator
    private set

  override fun onCreate() {
    super.onCreate()
    coordinator = TypingSessionCoordinator(applicationContext)
  }
}
