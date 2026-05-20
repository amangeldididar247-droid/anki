package com.example.ankistyle

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.room.*
import kotlinx.coroutines.flow.Flow

// ==========================================================================
// 1. КОМПОНЕНТЫ ЛОКАЛЬНОЙ БАЗЫ ДАННЫХ ROOM
// ==========================================================================
@Entity(tableName = "flashcards")
data class Flashcard(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    @ColumnInfo(name = "word") val word: String,
    @ColumnInfo(name = "translation") val translation: String,
    @ColumnInfo(name = "is_learned") val isLearned: Boolean = false
)

@Dao
interface FlashcardDao {
    @Query("SELECT * FROM flashcards")
    fun getAllCards(): Flow<List<Flashcard>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCard(card: Flashcard)

    @Update
    suspend fun updateCard(card: Flashcard)

    @Delete
    suspend fun deleteCard(card: Flashcard)
}

@Database(entities = [Flashcard::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun flashcardDao(): FlashcardDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "anki_database"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}

// ==========================================================================
// 2. ГЛАВНАЯ АКТИВНОСТЬ И НАВИГАЦИЯ С ЭКРАНОМ ВХОДА
// ==========================================================================
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                val navController = rememberNavController()

                // Навигационная разметка приложения
                NavHost(navController = navController, startDestination = "auth") {

                    // 1 ЭКРАН: Авторизация и Регистрация (Симуляция Firebase)
                    composable("auth") {
                        AuthScreen(onSuccessLogin = { email ->
                            // Переходим на главный экран и передаем email
                            navController.navigate("main/$email") {
                                popUpTo("auth") { inclusive = true } // Очищаем историю, чтоб нельзя было вернуться кнопкой Назад
                            }
                        })
                    }

                    // 2 ЭКРАН: Главный квиз Anki с карточками
                    composable("main/{email}") { backStackEntry ->
                        val email = backStackEntry.arguments?.getString("email") ?: "student@university.edu"
                        MainProfileScreen(
                            userEmail = email,
                            onLogout = {
                                navController.navigate("auth") {
                                    popUpTo("main/{email}") { inclusive = true }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}