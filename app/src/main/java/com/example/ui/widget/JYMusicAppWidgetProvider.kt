package com.example.ui.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.BitmapDrawable
import android.util.Log
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import coil.imageLoader
import coil.request.ImageRequest
import com.example.MainActivity
import com.example.R
import com.example.data.media.PlaybackService

class JYMusicAppWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_PLAY_PAUSE = "com.example.jymusic.ACTION_PLAY_PAUSE"
        const val ACTION_NEXT = "com.example.jymusic.ACTION_NEXT"
        const val ACTION_PREV = "com.example.jymusic.ACTION_PREV"

        fun updateAllWidgets(context: Context) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val thisWidget = ComponentName(context, JYMusicAppWidgetProvider::class.java)
            val allWidgetIds = appWidgetManager.getAppWidgetIds(thisWidget)
            for (widgetId in allWidgetIds) {
                updateAppWidget(context, appWidgetManager, widgetId)
            }
        }

        private fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_jy_music)
            val service = PlaybackService.instance
            val song = service?.playerState?.value?.currentSong
            val isPlaying = service?.playerState?.value?.isPlaying ?: false

            if (song != null) {
                views.setTextViewText(R.id.widget_title, song.title)
                views.setTextViewText(R.id.widget_artist, song.artist)
            } else {
                views.setTextViewText(R.id.widget_title, "JY Music")
                views.setTextViewText(R.id.widget_artist, "Ready to play")
            }

            views.setImageViewResource(
                R.id.widget_btn_play_pause,
                if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
            )

            val openAppIntent = Intent(context, MainActivity::class.java)
            val openAppPendingIntent = PendingIntent.getActivity(
                context, 0, openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openAppPendingIntent)

            val playPauseIntent = Intent(context, JYMusicAppWidgetProvider::class.java).apply {
                action = ACTION_PLAY_PAUSE
            }
            val playPausePendingIntent = PendingIntent.getBroadcast(
                context, 1, playPauseIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_btn_play_pause, playPausePendingIntent)

            val nextIntent = Intent(context, JYMusicAppWidgetProvider::class.java).apply {
                action = ACTION_NEXT
            }
            val nextPendingIntent = PendingIntent.getBroadcast(
                context, 2, nextIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_btn_next, nextPendingIntent)

            val prevIntent = Intent(context, JYMusicAppWidgetProvider::class.java).apply {
                action = ACTION_PREV
            }
            val prevPendingIntent = PendingIntent.getBroadcast(
                context, 3, prevIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_btn_prev, prevPendingIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)

            // The artwork was never set before, so the widget always showed the launcher icon.
            val artUri = song?.albumArtUri
            if (!artUri.isNullOrBlank()) {
                context.imageLoader.enqueue(
                    ImageRequest.Builder(context)
                        .data(artUri)
                        .allowHardware(false)
                        .size(160, 160)
                        .target(
                            onSuccess = { drawable ->
                                val bitmap = (drawable as? BitmapDrawable)?.bitmap
                                if (bitmap != null) {
                                    views.setImageViewBitmap(R.id.widget_art, bitmap)
                                    appWidgetManager.updateAppWidget(appWidgetId, views)
                                }
                            },
                            onError = { _, _ -> }
                        )
                        .build()
                )
            }
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (action != ACTION_PLAY_PAUSE && action != ACTION_NEXT && action != ACTION_PREV) return

        // Talking to the player through a MediaController also works when Android has killed the
        // app process, where the old PlaybackService.instance field was null and the buttons died.
        val pendingResult = goAsync()
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val controllerFuture = MediaController.Builder(context, token).buildAsync()
        controllerFuture.addListener({
            try {
                val controller = controllerFuture.get()
                when (action) {
                    ACTION_PLAY_PAUSE -> if (controller.isPlaying) controller.pause() else controller.play()
                    ACTION_NEXT -> controller.seekToNextMediaItem()
                    ACTION_PREV -> controller.seekToPreviousMediaItem()
                }
                MediaController.releaseFuture(controllerFuture)
            } catch (e: Exception) {
                Log.w("JYWidget", "Could not reach the player", e)
            } finally {
                updateAllWidgets(context)
                pendingResult.finish()
            }
        }, ContextCompat.getMainExecutor(context))
    }
}
