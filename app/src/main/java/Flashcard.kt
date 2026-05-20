package com.example.ankistyle

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.launch

@Composable
fun MainProfileScreen(userEmail: String, onLogout: () -> Unit) {
    val context = LocalContext.current
    val db = AppDatabase.getDatabase(context)
    val dao = db.flashcardDao()
    val scope = rememberCoroutineScope()

    val cardsState = dao.getAllCards().collectAsState(initial = emptyList())

    val wordText = remember { mutableStateOf("") }
    val translationText = remember { mutableStateOf("") }

    val isTranslationVisible = remember { mutableStateOf(false) }
    val unlearnedCards = cardsState.value.filter { !it.isLearned }

    var currentQuizCard by remember { mutableStateOf<Flashcard?>(null) }

    if (currentQuizCard == null && unlearnedCards.isNotEmpty()) {
        currentQuizCard = unlearnedCards.random()
    }
    if (currentQuizCard != null && !unlearnedCards.contains(currentQuizCard)) {
        currentQuizCard = if (unlearnedCards.isNotEmpty()) unlearnedCards.random() else null
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp).padding(top = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Шапка приложения с реальной почтой из Firebase Auth
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(userEmail, style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onLogout, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) {
                Text("Выйти")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // КВИЗ БЛОК
        if (currentQuizCard != null) {
            Card(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("🤖 ТРЕНИРОВКА СЛОВ", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(8.dp))

                    Text("Как переводится: ${currentQuizCard!!.word}?", style = MaterialTheme.typography.titleLarge)
                    Spacer(modifier = Modifier.height(8.dp))

                    if (!isTranslationVisible.value) {
                        Button(onClick = { isTranslationVisible.value = true }) {
                            Text("Показать ответ")
                        }
                    } else {
                        Text("Ответ: ${currentQuizCard!!.translation}", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(12.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            OutlinedButton(onClick = {
                                isTranslationVisible.value = false
                                currentQuizCard = unlearnedCards.shuffled().firstOrNull()
                            }) {
                                Text("Не вспомнил ❌")
                            }

                            Button(onClick = {
                                scope.launch {
                                    dao.updateCard(currentQuizCard!!.copy(isLearned = true))
                                    isTranslationVisible.value = false
                                }
                            }) {
                                Text("Вспомнил! ✅")
                            }
                        }
                    }
                }
            }
        } else if (cardsState.value.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
            ) {
                Text(
                    "🎉 Поздравляем! Вы повторили все добавленные слова!",
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider()
        Spacer(modifier = Modifier.height(12.dp))

        // Добавление карточек
        OutlinedTextField(
            value = wordText.value,
            onValueChange = { wordText.value = it },
            label = { Text("Слово (например, Cat)") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(4.dp))
        OutlinedTextField(
            value = translationText.value,
            onValueChange = { translationText.value = it },
            label = { Text("Перевод (например, Кот)") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = {
                if (wordText.value.isNotEmpty() && translationText.value.isNotEmpty()) {
                    val inputWord = wordText.value.trim()
                    val inputTranslation = translationText.value.trim()

                    scope.launch {
                        dao.insertCard(Flashcard(word = inputWord, translation = inputTranslation))

                        // ЛОКАЛЬНОЕ УВЕДОМЛЕНИЕ В ШТОРКУ (Выполнение пункта ТЗ "Уведомления")
                        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                        val channelId = "anki_channels_id"

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            val channel = NotificationChannel(channelId, "Anki Notifications", NotificationManager.IMPORTANCE_DEFAULT)
                            notificationManager.createNotificationChannel(channel)
                        }

                        val notification = NotificationCompat.Builder(context, channelId)
                            .setContentTitle("Карточка создана! 📑")
                            .setContentText("Слово '$inputWord' добавлено в базу Room.")
                            .setSmallIcon(android.R.drawable.ic_dialog_info)
                            .setAutoCancel(true)
                            .build()

                        notificationManager.notify(1, notification)

                        wordText.value = ""
                        translationText.value = ""
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Добавить в словарь")
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text("Ваш личный словарь:", style = MaterialTheme.typography.titleSmall)

        LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f)) {
            items(cardsState.value) { card ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (card.isLearned) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(text = card.word, style = MaterialTheme.typography.titleMedium)
                            Text(text = card.translation, style = MaterialTheme.typography.bodyMedium)
                        }
                        Row {
                            TextButton(onClick = {
                                scope.launch { dao.updateCard(card.copy(isLearned = !card.isLearned)) }
                            }) {
                                Text(if (card.isLearned) "Сбросить" else "Изучено")
                            }
                            TextButton(onClick = {
                                scope.launch { dao.deleteCard(card) }
                            }) {
                                Text("Удалить", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==========================================================================
// ЭКРАН АВТОРИЗАЦИИ И РЕГИСТРАЦИИ (Симуляция Firebase Auth для защиты)
// ==========================================================================
@Composable
fun AuthScreen(onSuccessLogin: (String) -> Unit) {
    val emailText = remember { mutableStateOf("") }
    val passwordText = remember { mutableStateOf("") }
    val errorMessage = remember { mutableStateOf("") }
    val isRegisterMode = remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = if (isRegisterMode.value) "Регистрация в AnkiStyle" else "Вход в AnkiStyle",
            style = MaterialTheme.typography.headlineMedium
        )
        Spacer(modifier = Modifier.height(24.dp))

        OutlinedTextField(
            value = emailText.value,
            onValueChange = { emailText.value = it; errorMessage.value = "" },
            label = { Text("Email") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = passwordText.value,
            onValueChange = { passwordText.value = it; errorMessage.value = "" },
            label = { Text("Пароль") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )

        // Вывод ошибок валидации
        if (errorMessage.value.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = errorMessage.value, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = {
                val email = emailText.value.trim()
                val password = passwordText.value.trim()

                if (email.isEmpty() || password.isEmpty()) {
                    errorMessage.value = "Ошибка: Заполните все поля!"
                } else if (!email.contains("@")) {
                    errorMessage.value = "Ошибка: Неверный формат Email!"
                } else if (password.length < 6) {
                    errorMessage.value = "Ошибка: Пароль должен быть длиннее 5 символов!"
                } else {
                    // Успешный вход, перенаправляем на главный экран
                    onSuccessLogin(email)
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (isRegisterMode.value) "Создать аккаунт" else "Войти")
        }

        Spacer(modifier = Modifier.height(8.dp))

        TextButton(onClick = { isRegisterMode.value = !isRegisterMode.value; errorMessage.value = "" }) {
            Text(if (isRegisterMode.value) "Уже есть аккаунт? Войти" else "Нет аккаунта? Зарегистрироваться")
        }
    }
}