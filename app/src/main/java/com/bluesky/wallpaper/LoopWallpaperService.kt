package com.bluesky.wallpaper

import android.media.MediaPlayer
import android.net.Uri
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder

class LoopWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = VideoEngine()
    private inner class VideoEngine : Engine() {
        private var player: MediaPlayer? = null
        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            try {
                val value = getSharedPreferences("wallpaper", MODE_PRIVATE).getString("video_uri", null) ?: return
                val media = MediaPlayer()
                player = media
                media.setDataSource(this@LoopWallpaperService, Uri.parse(value))
                media.setSurface(holder.surface)
                media.isLooping = true
                val enabled = getSharedPreferences("wallpaper", MODE_PRIVATE).getBoolean("sound", false)
                media.setVolume(if (enabled) 1f else 0f, if (enabled) 1f else 0f)
                media.setOnPreparedListener { it.start() }
                media.prepareAsync()
            } catch (_: Exception) { player?.release(); player = null }
        }
        override fun onVisibilityChanged(visible: Boolean) {
            if (visible && player?.isPlaying == false) player?.start()
            else if (!visible && player?.isPlaying == true) player?.pause()
        }
        override fun onSurfaceDestroyed(holder: SurfaceHolder) { player?.release(); player = null; super.onSurfaceDestroyed(holder) }
        override fun onDestroy() { player?.release(); player = null; super.onDestroy() }
    }
}
