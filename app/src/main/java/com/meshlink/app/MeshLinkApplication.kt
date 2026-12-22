package com.meshlink.app

import android.app.Application
import com.meshlink.app.data.MeshRepositoryImpl
import com.meshlink.app.domain.repository.MeshRepository

class AppContainer(application: Application) {
    private val repositoryImpl = MeshRepositoryImpl(application.applicationContext)
    val meshRepository: MeshRepository = repositoryImpl

    fun startBleEngine() = repositoryImpl.startBleEngineInternal()
    fun stopBleEngine() = repositoryImpl.stopBleEngineInternal()
    fun registerBackgroundWakeScan() = repositoryImpl.registerBackgroundWakeScanInternal()
}

class MeshLinkApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
