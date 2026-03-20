package com.example.myapplication2

import android.os.Bundle
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.*
import java.io.File
import java.security.MessageDigest

class MainActivity : AppCompatActivity() {

    companion object {
        private const val TAG = "DUPLICATES_APP"
        private const val TIMEOUT_SECONDS = 10L
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        startDuplicateSearch()
    }

    private fun startDuplicateSearch() {
        lifecycleScope.launch {

            val rootPath = filesDir.absolutePath

            Log.d(TAG, "Поиск JSON в: $rootPath")
            Log.d(TAG, "Таймаут: $TIMEOUT_SECONDS сек")

            val result = withTimeoutOrNull(TIMEOUT_SECONDS * 1000) {
                findJsonDuplicates(rootPath)
            }

            when {
                result == null -> {
                    Log.e(TAG, "Поиск прерван по таймауту")
                }

                result.isEmpty() -> {
                    Log.d(TAG, "Дубликаты не найдены")
                }

                else -> {
                    Log.d(TAG, "Найдены дубликаты:")

                    result.forEachIndexed { index, group ->
                        Log.d(TAG, "Группа ${index + 1}:")
                        group.forEach {
                            Log.d(TAG, "  ${it.absolutePath}")
                        }
                    }
                }
            }
        }
    }

    private suspend fun findJsonDuplicates(rootPath: String): List<List<File>> = coroutineScope {

        val rootDir = File(rootPath)

        if (!rootDir.exists() || !rootDir.isDirectory) {
            Log.e(TAG, "Неверная директория")
            return@coroutineScope emptyList()
        }

        val jsonFiles = findJsonFiles(rootDir)

        Log.d(TAG, "Найдено файлов: ${jsonFiles.size}")

        val hashMap = mutableMapOf<String, MutableList<File>>()

        jsonFiles.map { file ->
            async {
                try {
                    val hash = computeSha256(file)
                    file to hash
                } catch (e: Exception) {
                    Log.e(TAG, "Ошибка: ${file.name}")
                    file to null
                }
            }
        }.awaitAll().forEach { (file, hash) ->
            if (hash != null) {
                hashMap.getOrPut(hash) { mutableListOf() }.add(file)
            }
        }

        return@coroutineScope hashMap.values
            .filter { it.size > 1 }
    }

    private fun findJsonFiles(dir: File): List<File> {
        val result = mutableListOf<File>()

        dir.listFiles()?.forEach { file ->
            when {
                file.isDirectory -> result.addAll(findJsonFiles(file))
                file.extension.equals("json", true) -> result.add(file)
            }
        }

        return result
    }

    private suspend fun computeSha256(file: File): String =
        withContext(Dispatchers.IO) {

            val digest = MessageDigest.getInstance("SHA-256")

            file.inputStream().use { input ->
                val buffer = ByteArray(8192)
                var bytesRead: Int

                while (input.read(buffer).also { bytesRead = it } != -1) {
                    digest.update(buffer, 0, bytesRead)
                }
            }

            digest.digest().joinToString("") { "%02x".format(it) }
        }
}