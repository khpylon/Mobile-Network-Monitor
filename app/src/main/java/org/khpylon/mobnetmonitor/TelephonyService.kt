package org.khpylon.mobnetmonitor

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.IBinder
import android.telephony.ServiceState
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.time.LocalDateTime
import java.time.ZoneId
import androidx.core.net.toUri
import java.util.UUID

class TelephonyService : Service() {

    // Expose the running state to the rest of the application
    companion object {
        var isRunning = false
            private set
    }

    private var mediaPlayer: MediaPlayer? = null
    private lateinit var telephonyManager: TelephonyManager
    private var telephonyCallback: ServiceStateCallback? = null
    private val NOTIFICATION_ID = 101
    private val CHANNEL_ID = "telephony_service_channel"

    private val NOTIFICATION_ID2 = 102
    private val CHANNEL_ID2 = "telephony_service_channel2_"

    override fun onCreate() {
        super.onCreate()
        telephonyManager = getSystemService(TELEPHONY_SERVICE) as TelephonyManager
        isRunning = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createNotificationChannel()

        // Start the service in the foreground
        startForeground(
            NOTIFICATION_ID,
            buildNotification("Monitoring network status..."),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        )

        registerTelephonyCallback()

        // Sticky ensures the service restarts if killed by the system
        return START_STICKY
    }


    private fun registerTelephonyCallback() {
        if (telephonyCallback == null) {
            telephonyCallback = ServiceStateCallback()
            try {
                telephonyManager.registerTelephonyCallback(
                    ContextCompat.getMainExecutor(this),
                    telephonyCallback!!
                )
            } catch (e: SecurityException) {
                Log.e("TelephonyService", "Missing READ_PHONE_STATE permission", e)
                stopSelf()
            }
        }
    }

    private fun unregisterTelephonyCallback() {
        telephonyCallback?.let {
            telephonyManager.unregisterTelephonyCallback(it)
            telephonyCallback = null
        }
    }

    override fun onDestroy() {
        unregisterTelephonyCallback()
        super.onDestroy()
        isRunning = false
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun playRingtone() {
        if (mediaPlayer == null) {

            // Just in case we're already playing a sound, stop it
            releasePlayer()

            // Get the ringtone to use
            val storage = Storage(applicationContext)
            val ringtoneUri = storage.ringTone

            mediaPlayer = MediaPlayer().apply {
                setDataSource(applicationContext, ringtoneUri)

                // Configure audio attributes for a Ringtone stream
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )

                setOnPreparedListener {
                    start()
                }
                setOnCompletionListener {
                    releasePlayer()
                }

                // AudioAttributes.USAGE_NOTIFICATION apparently does not loop, but just to be sure
                isLooping = false
                prepare()
            }
        }
    }

    private fun releasePlayer() {
        mediaPlayer?.apply {
            if (isPlaying) {
                stop()
            }
            release()
        }
        mediaPlayer = null
    }

    // Inner class defining the listener
    private inner class ServiceStateCallback : TelephonyCallback(),
        TelephonyCallback.ServiceStateListener {
        override fun onServiceStateChanged(serviceState: ServiceState) {

            // Ignore Airplane mode changes; they don't seem to tell anything useful
            if (serviceState.state == ServiceState.STATE_POWER_OFF) {
                Log.d(
                    Constants.LOGTAG,
                    "TelephonyService.onServiceStateChanged(): ignoring change to STATE_POWER_OFF"
                )
            } else {
                val storage = Storage(applicationContext)

                // Get time of the last service state change
                val lastTime = storage.lastTime

                // Find time ten seconds prior from right now
                val nowTime = LocalDateTime.now(ZoneId.systemDefault())
                val thenTime = nowTime.minusSeconds(10).atZone(ZoneId.systemDefault()).toInstant()
                    .toEpochMilli()

                // If state changes from "out of service" to "in service", play notification sound
                if (storage.serviceState != ServiceState.STATE_IN_SERVICE && serviceState.state == ServiceState.STATE_IN_SERVICE) {
                    // If it hasn't been ten seconds since the last change, ignore it
                    if (thenTime < lastTime) {
                        Log.d(
                            Constants.LOGTAG,
                            "TelephonyService.onServiceStateChanged(): less than 10 seconds elapsed since last change, so not playing alarm"
                        )
                    } else {
                        createNotificationChannel()

                        val notificationManager =
                            getSystemService(NOTIFICATION_SERVICE) as NotificationManager

                        if (storage.alertMode == StorageConstants.MODE_SOUND) {
                            playRingtone()
                        } else
                            if (storage.alertMode == StorageConstants.MODE_NOTIFICATION
                                || storage.alertMode == StorageConstants.MODE_BOTH
                            ) {
                                notificationManager.notify(
                                    NOTIFICATION_ID2,
                                    NotificationCompat.Builder(applicationContext, getNotificationChannelId())
                                        .setContentText(getString(R.string.network_restored_message))
                                        .setSmallIcon(R.drawable.cell_4_bar_alert)
                                        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                                        .build()

                                )
                            }

                        Log.d(
                            Constants.LOGTAG,
                            "TelephonyService.onServiceStateChanged(): playing alarm"
                        )
                    }
                }

                val statusText = when (serviceState.state) {
                    ServiceState.STATE_IN_SERVICE -> getString(R.string.connected_to_network_message)
                    ServiceState.STATE_OUT_OF_SERVICE -> getString(R.string.not_connected_to_network_message)
                    ServiceState.STATE_EMERGENCY_ONLY -> getString(R.string.emergency_calls_only_message)
                    ServiceState.STATE_POWER_OFF -> getString(R.string.radio_off_airplane_mode_message)
                    else -> getString(R.string.unknown_state_message)
                }

                // Send notification
                val notificationManager =
                    getSystemService(NOTIFICATION_SERVICE) as NotificationManager
                notificationManager.notify(NOTIFICATION_ID, buildNotification(statusText))

                // if state changes, save the new state and current time
                if (storage.serviceState != serviceState.state) {
                    storage.serviceState = serviceState.state
                    storage.lastTime =
                        nowTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    Log.d(
                        Constants.LOGTAG,
                        "TelephonyService.onServiceStateChanged(): mode change to $statusText"
                    )
                }
            }
        }
    }

    // Helper to generate the ongoing notification
    private fun buildNotification(contentText: String): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentText(contentText)
            .setSmallIcon(R.drawable.cell_4_bar_alert)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Mobile Network Monitor Channel",
            NotificationManager.IMPORTANCE_LOW
        )
        manager?.createNotificationChannel(channel)

        val storage = Storage(applicationContext)
        val alertMode = storage.alertMode

        val silentUri = "file:///assets/silence.mp3".toUri()

        val currentChannelId = getNotificationChannelId()
        val currentChannel = manager.getNotificationChannel(currentChannelId)

        // Check conditions under which we need to rebuild the channel
        val rebuildChannel = currentChannel == null
                || (alertMode == StorageConstants.MODE_NOTIFICATION && currentChannel.sound != silentUri)
                || (alertMode == StorageConstants.MODE_BOTH &&
                (storage.applyRingtone && currentChannel.sound != storage.ringTone
                        || !storage.applyRingtone && currentChannel.sound == storage.ringTone))

        if (rebuildChannel) {
            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val newChannelId = getNewNotificationChannelId()
            val newChannel = NotificationChannel(
                newChannelId,
                "Other Mobile Network Monitor Channel",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "General information from the app"

                // Set non-default ringtone to use
                if (alertMode == StorageConstants.MODE_NOTIFICATION) {
                    setSound(silentUri, attributes)
                } else if (storage.applyRingtone) {
                    setSound(storage.ringTone, attributes)
                }
            }
            manager.createNotificationChannel(newChannel)
            manager.deleteNotificationChannel(currentChannelId)
            Log.d (Constants.LOGTAG, "TelephonyService.createNotificationChannel(): building channel")
        }
    }

    // https://stackoverflow.com/questions/55717770/cant-update-sound-programmatically-for-notification-channel-on-android-oreo

    // Extract actual notification channel name using base string
    private fun getNotificationChannelId(): String {
        val manager = getSystemService(NotificationManager::class.java)
        for (channel in manager.notificationChannels) {
            if (channel.id.startsWith(CHANNEL_ID2)) {
                return channel.id
            }
        }
        return getNewNotificationChannelId()
    }

    // Create new notification channel name using base string
    private fun getNewNotificationChannelId(): String {
        return CHANNEL_ID2 + UUID.randomUUID().toString().substring(0, 10)
    }

}

