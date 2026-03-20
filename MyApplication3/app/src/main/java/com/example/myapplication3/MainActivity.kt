package com.example.myapplication3

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import java.io.InputStream

// Активити

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RepositorySearchScreen()
        }
    }
}

// класс данных

@Serializable
data class Repo(
    val full_name: String,
    val description: String,
    val stargazers_count: Int,
    val language: String
)

// экран

@Composable
fun RepositorySearchScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var repositories by remember { mutableStateOf<List<Repo>>(emptyList()) }
    var searchResults by remember { mutableStateOf<List<Repo>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var isInitialLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var searchJob by remember { mutableStateOf<Job?>(null) }

    //  Загрузка данных
    LaunchedEffect(Unit) {
        isInitialLoading = true
        errorMessage = null

        try {
            val deferredRepos = coroutineScope.async(Dispatchers.IO) {
                loadRepositoriesFromJson(context)
            }
            val loadedRepos = deferredRepos.await()
            repositories = loadedRepos
            searchResults = loadedRepos
        } catch (e: IOException) {
            errorMessage = "Ошибка загрузки файла: ${e.message}"
        } catch (e: Exception) {
            errorMessage = "Ошибка парсинга JSON: ${e.message}"
        } finally {
            isInitialLoading = false
        }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        //  Поле поиска
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { query ->
                searchQuery = query
                searchJob?.cancel()
                searchJob = coroutineScope.launch {
                    delay(300) //----------------------------Задержка
                    if (!isActive) return@launch
                    isLoading = true
                    try {
                        val results = withContext(Dispatchers.Default) {
                            performSearch(repositories, query)
                        }
                        if (isActive) searchResults = results
                    } catch (e: CancellationException) {
                        // игнор
                    } finally {
                        if (isActive) isLoading = false
                    }
                }
            },
            label = { Text("Поиск репозиториев") },
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            enabled = !isInitialLoading && errorMessage == null,
            singleLine = true
        )

        //  Состояния
        when {
            isInitialLoading -> LoadingState()
            errorMessage != null -> ErrorState(errorMessage!!) {
                coroutineScope.launch {
                    isInitialLoading = true
                    errorMessage = null
                    try {
                        val loadedRepos = withContext(Dispatchers.IO) {
                            loadRepositoriesFromJson(context)
                        }
                        repositories = loadedRepos
                        searchResults = loadedRepos
                    } catch (e: Exception) {
                        errorMessage = "Повторная попытка не удалась: ${e.message}"
                    } finally {
                        isInitialLoading = false
                    }
                }
            }
            repositories.isEmpty() -> EmptyState()
            else -> {
                if (isLoading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    items(searchResults, key = { it.full_name }) { repo ->
                        RepositoryItem(repo)
                    }
                    if (searchResults.isEmpty() && searchQuery.isNotBlank()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Ничего не найдено по \"$searchQuery\"")
                            }
                        }
                    }
                }
            }
        }
    }
}

// загрузка файла
private suspend fun loadRepositoriesFromJson(context: android.content.Context): List<Repo> =
    withContext(Dispatchers.IO) {
        delay(1000)
        val inputStream: InputStream = context.assets.open("github_repos.json")
        val jsonString = inputStream.bufferedReader().use { it.readText() }
        Json { ignoreUnknownKeys = true; coerceInputValues = true }
            .decodeFromString<List<Repo>>(jsonString)
    }

// поиск
private suspend fun performSearch(repositories: List<Repo>, query: String): List<Repo> =
    withContext(Dispatchers.Default) {
        delay(100)
        if (query.isBlank()) repositories
        else repositories.filter { repo ->
            repo.full_name.contains(query, true) ||
                    repo.description.contains(query, true) ||
                    repo.language.contains(query, true)
        }
    }


@Composable private fun LoadingState() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Spacer(Modifier.height(16.dp))
            Text("Загрузка репозиториев...")
        }
    }
}

@Composable private fun ErrorState(message: String, onRetry: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Ошибка", color = MaterialTheme.colorScheme.error)
            Spacer(Modifier.height(8.dp))
            Text(message)
            Spacer(Modifier.height(16.dp))
            Button(onClick = onRetry) { Text("Повторить") }
        }
    }
}

@Composable private fun EmptyState() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text("Нет доступных репозиториев")
    }
}

@Composable private fun RepositoryItem(repo: Repo) {
    Card(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(repo.full_name, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(repo.description, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${repo.stargazers_count}", style = MaterialTheme.typography.bodySmall)
                Text(repo.language, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}