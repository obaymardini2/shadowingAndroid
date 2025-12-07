package com.example.shadowingandroid.utils

import android.content.Context
import android.util.Log
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File

class YouTubeDownloader(private val context: Context) {

    init {
        try {
            YoutubeDL.getInstance().init(context)
        } catch (e: Exception) {
            Log.e("YouTubeDownloader", "Failed to init YoutubeDL", e)
        }
    }

    fun downloadAudio(url: String, outputFile: File): Boolean {
        val request = YoutubeDLRequest(url)
        request.addOption("-f", "bestaudio/best")
        request.addOption("-o", outputFile.absolutePath)
        
        // We want to force overwrite or handle it manually
        if (outputFile.exists()) outputFile.delete()

        return try {
            YoutubeDL.getInstance().execute(request, null, null)
            true
        } catch (e: Exception) {
            Log.e("YouTubeDownloader", "Download failed", e)
            false
        }
    }
    
    fun downloadVideo(url: String, outputFile: File): Boolean {
        val request = YoutubeDLRequest(url)
        // Download best format that has both audio and video, compatible with Android (mp4)
        request.addOption("-f", "best[ext=mp4]") 
        request.addOption("-o", outputFile.absolutePath)

        if (outputFile.exists()) outputFile.delete()

        return try {
            YoutubeDL.getInstance().execute(request, null, null)
            true
        } catch (e: Exception) {
            Log.e("YouTubeDownloader", "Video download failed", e)
            false
        }
    }
}
