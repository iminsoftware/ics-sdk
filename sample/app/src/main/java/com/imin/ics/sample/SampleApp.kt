package com.imin.ics.sample

import android.app.Application
import com.imin.ics.sdk.ICS
import com.imin.ics.sdk.IcsConfig
import com.imin.ics.sdk.IcsInitCallback
import com.imin.ics.sdk.IcsNegotiationException

/**
 * Initializes the iCS SDK once for the whole app (Guide §3.1).
 *
 * The connection state is kept here so every screen can show whether the
 * device service is ready.
 */
class SampleApp : Application() {

    enum class State { CONNECTING, CONNECTED, DISCONNECTED, FAILED, RELEASED }

    fun interface StateListener {
        fun onStateChanged(state: State, detail: String)
    }

    var state: State = State.CONNECTING
        private set
    var stateDetail: String = ""
        private set

    private val listeners = mutableListOf<StateListener>()

    override fun onCreate() {
        super.onCreate()
        instance = this
        initSdk()
    }

    /** Guide §3.1 / §3.2: build the init options and connect to the device service. */
    fun initSdk() {
        updateState(State.CONNECTING, "")

        val config = IcsConfig.Builder()
            // Minimum iCS SDK version this app needs (Guide §3.2).
            .requireMinVersion("1.0.0")
            // APIs this app depends on. init() throws if one is unavailable (Guide §3.2).
            .requireApis(setOf("printer.print", "scanner.config"))
            // Keep preview APIs off in production apps.
            .allowPreview(false)
            .build()

        try {
            // All IcsInitCallback methods are called on the main thread.
            ICS.init(this, config, object : IcsInitCallback {
                override fun onConnected() {
                    // The SDK is ready. Device features can be called from now on.
                    updateState(State.CONNECTED, "")
                }

                override fun onDisconnected() {
                    // The device service went away. Calls now return 1002 until it reconnects.
                    updateState(State.DISCONNECTED, "")
                }

                override fun onFailed(code: Int, message: String) {
                    // See Guide §4.3 for the meaning of each code.
                    updateState(State.FAILED, "code=$code, $message")
                }
            })
        } catch (e: IcsNegotiationException) {
            // Thrown when requireMinVersion / requireApis are not satisfied (1010 / 1011).
            updateState(State.FAILED, "code=${e.code}, ${e.message}")
        } catch (e: Exception) {
            // Any other init error. Show it instead of crashing the app.
            updateState(State.FAILED, "${e.javaClass.simpleName}: ${e.message}")
        }
    }

    /** Guide §3.4: release the SDK. Call initSdk() again before using any feature. */
    fun releaseSdk() {
        ICS.release()
        updateState(State.RELEASED, "")
    }

    fun addListener(listener: StateListener) {
        listeners += listener
        listener.onStateChanged(state, stateDetail)
    }

    fun removeListener(listener: StateListener) {
        listeners -= listener
    }

    private fun updateState(newState: State, detail: String) {
        state = newState
        stateDetail = detail
        listeners.toList().forEach { it.onStateChanged(newState, detail) }
    }

    companion object {
        lateinit var instance: SampleApp
            private set
    }
}
