package com.grandemeuamigo.agente

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import kotlinx.coroutines.tasks.await

/**
 * Envia apenas estado técnico básico: modelo, bateria, carregamento,
 * tipo de rede e hora da última sincronização.
 */
class SincronizadorRemoto(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val user = FirebaseAuth.getInstance().currentUser ?: return Result.failure()
        return try {
            val id = Settings.Secure.getString(
                applicationContext.contentResolver,
                Settings.Secure.ANDROID_ID
            ) ?: "android-device"

            val ref = FirebaseDatabase.getInstance()
                .reference.child("users").child(user.uid)
                .child("devices").child(id)

            val data = mapOf(
                "name" to "${Build.MANUFACTURER} ${Build.MODEL}",
                "role" to "agente",
                "online" to true,
                "battery" to batteryLevel(),
                "charging" to isCharging(),
                "network" to networkType(),
                "lastSeen" to ServerValue.TIMESTAMP
            )
            ref.updateChildren(data).await()
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private fun batteryLevel(): Int {
        val manager = applicationContext.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        return manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    }

    private fun isCharging(): Boolean {
        val intent = applicationContext.registerReceiver(
            null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        )
        val state = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        return state == BatteryManager.BATTERY_STATUS_CHARGING ||
            state == BatteryManager.BATTERY_STATUS_FULL
    }

    private fun networkType(): String {
        val manager = applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE)
                as ConnectivityManager
        val network = manager.activeNetwork ?: return "offline"
        val caps = manager.getNetworkCapabilities(network) ?: return "offline"
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Dados móveis"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Outra ligação"
        }
    }

    companion object {
        const val WORK_NAME = "grande_meu_amigo_sync"
    }
}
