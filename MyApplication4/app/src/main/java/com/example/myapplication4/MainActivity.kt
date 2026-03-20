package com.example.myapplication4

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.gson.Gson
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext

data class Post(
    val id: Int,
    val userId: Int,
    val title: String,
    val body: String
)

data class Author(
    val id: Int,
    val name: String,
    val avatarColor: String
)

data class Comment(
    val id: Int,
    val postId: Int,
    val name: String,
    val body: String
)

sealed class LoadState<out T> {
    object Loading : LoadState<Nothing>()
    data class Ready<T>(val data: T) : LoadState<T>()
    data class Error(val throwable: Throwable?) : LoadState<Nothing>()
}

data class PostUiState(
    val post: Post,
    val avatarState: LoadState<Author> = LoadState.Loading,
    val commentsState: LoadState<List<Comment>> = LoadState.Loading
)

class PostRepository(private val context: Context) {
    private suspend fun loadJson(fileName: String) = withContext(Dispatchers.IO) {
        context.assets.open(fileName).bufferedReader().use { it.readText() }
    }

    suspend fun getPosts(): List<Post> {
        delay(500)
        val json = loadJson("social_posts.json")
        return Gson().fromJson(json, Array<Post>::class.java).toList()
    }

    suspend fun getAuthorById(userId: Int): Author? {
        delay(300)
        val json = loadJson("authors.json")
        return Gson().fromJson(json, Array<Author>::class.java).toList().find { it.id == userId }
    }

    suspend fun getCommentsForPost(postId: Int): List<Comment> {
        delay(400)
        val json = loadJson("comments.json")
        return Gson().fromJson(json, Array<Comment>::class.java).toList()
            .filter { it.postId == postId }
    }
}

class PostsViewModel(private val repository: PostRepository) : ViewModel() {
    private val _postsState = MutableStateFlow<List<PostUiState>>(emptyList())
    val postsState: StateFlow<List<PostUiState>> = _postsState.asStateFlow()

    private var currentLoadJob: Job? = null

    init {
        loadPosts()
    }

    fun loadPosts() {
        currentLoadJob?.cancel()
        currentLoadJob = viewModelScope.launch {
            try {
                _postsState.value = emptyList()
                val posts = withContext(Dispatchers.IO) { repository.getPosts().take(15) }
                val postsUi = posts.map { PostUiState(it) }
                _postsState.value = postsUi

                posts.forEachIndexed { index, post ->
                    launchPostDataLoad(index, post)
                }
            } catch (e: Exception) {
                e.printStackTrace()
                _postsState.value = emptyList()
            }
        }
    }

    private fun CoroutineScope.launchPostDataLoad(index: Int, post: Post) {
        launch {
            try {
                supervisorScope {
                    val avatarDeferred = async {
                        try {
                            val author = repository.getAuthorById(post.userId)
                            author?.let { LoadState.Ready(it) } ?: LoadState.Error(null)
                        } catch (e: Exception) {
                            LoadState.Error(e)
                        }
                    }
                    val commentsDeferred = async {
                        try {
                            LoadState.Ready(repository.getCommentsForPost(post.id))
                        } catch (e: Exception) {
                            LoadState.Error(e)
                        }
                    }

                    val avatarState = avatarDeferred.await()
                    val commentsState = commentsDeferred.await()

                    _postsState.update { currentList ->
                        if (index < currentList.size) {
                            currentList.toMutableList().apply {
                                set(
                                    index, currentList[index].copy(
                                        avatarState = avatarState,
                                        commentsState = commentsState
                                    )
                                )
                            }
                        } else currentList
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun refresh() {
        loadPosts()
    }

    override fun onCleared() {
        currentLoadJob?.cancel()
        super.onCleared()
    }
}

class PostsViewModelFactory(private val repository: PostRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(PostsViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return PostsViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val repository = PostRepository(applicationContext)
            val factory = PostsViewModelFactory(repository)
            val viewModel: PostsViewModel = viewModel(factory = factory)
            viewModel.PostsScreen()
        }
    }
}

@Composable
fun PostsViewModel.PostsScreen() {
    val posts by postsState.collectAsState()
    val coroutineScope = rememberCoroutineScope()

    Column {
        Spacer(Modifier.height(60.dp))
        Button(
            onClick = { coroutineScope.launch { refresh() } },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Обновить") }

        LazyColumn {
            items(posts) { postUi ->
                PostCard(postUi)
            }
        }
    }
}

@Composable
fun PostCard(postUi: PostUiState) {
    Card(modifier = Modifier.padding(8.dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = postUi.post.title, fontWeight = FontWeight.Bold)
            Text(text = postUi.post.body, maxLines = 3)
            Spacer(Modifier.height(8.dp))

            when (val avatar = postUi.avatarState) {
                is LoadState.Loading -> {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    Text("Загрузка автора...")
                }

                is LoadState.Ready -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .background(Color(android.graphics.Color.parseColor(avatar.data.avatarColor)))
                        )
                        Text(avatar.data.name, modifier = Modifier.padding(start = 8.dp))
                    }
                }

                is LoadState.Error -> Text("Не удалось загрузить автора")
            }

            Spacer(Modifier.height(8.dp))

            when (val comments = postUi.commentsState) {
                is LoadState.Loading -> {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text("Загрузка комментариев...")
                }

                is LoadState.Ready -> {
                    Text("Комментарии (${comments.data.size}):")
                    Column {
                        comments.data.take(2).forEach { comment ->
                            Text("${comment.name}: ${comment.body.take(30)}...", fontSize = 12.sp)
                        }
                    }
                }

                is LoadState.Error -> Text("Не удалось загрузить комментарии")
            }
        }
    }
}