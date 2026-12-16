package fr.ialocale

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import android.widget.Toast

/** Garde l'appli (et donc l'IA) active quand l'ecran est eteint. */
class KeepAliveService : Service() {
    private var lock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel("ia", "IA locale", NotificationManager.IMPORTANCE_LOW))
        }
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(this, "ia")
            else Notification.Builder(this)
        val n = builder
            .setContentTitle("IA locale active")
            .setContentText("Elle continue de tourner ecran eteint")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentIntent(open).setOngoing(true).build()
        try {
            if (Build.VERSION.SDK_INT >= 34)
                startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            else startForeground(1, n)
        } catch (e: RuntimeException) {
            Log.e("KeepAliveService", "Foreground service could not start", e)
            Toast.makeText(this, "Service d'arrière-plan indisponible : ${e.message}", Toast.LENGTH_LONG).show()
            stopSelf()
            return
        }
        try {
            lock = (getSystemService(POWER_SERVICE) as PowerManager)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ialocale:cpu").apply { acquire() }
        } catch (e: SecurityException) {
            Log.e("KeepAliveService", "Wake lock permission denied", e)
            Toast.makeText(this, "Verrouillage CPU indisponible : ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
    override fun onStartCommand(i: Intent?, f: Int, s: Int) = START_STICKY
    override fun onDestroy() { lock?.release(); super.onDestroy() }
    override fun onBind(i: Intent?): IBinder? = null
}
