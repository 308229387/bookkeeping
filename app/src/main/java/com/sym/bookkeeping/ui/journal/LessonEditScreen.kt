package com.sym.bookkeeping.ui.journal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sym.bookkeeping.ui.TradeViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LessonEditScreen(
    lessonId: Long?,
    viewModel: TradeViewModel,
    onBack: () -> Unit
) {
    val editing by viewModel.editingLesson.collectAsStateWithLifecycle()
    val creating = lessonId == null || lessonId == 0L

    LaunchedEffect(lessonId) {
        if (creating || lessonId == null) {
            viewModel.startCreateLesson()
        } else {
            viewModel.loadLessonForEdit(lessonId)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (creating) "新增经验教训" else "编辑经验教训") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "记事后要记住的错法。已有配图会保留",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = editing.title,
                onValueChange = { v -> viewModel.updateEditingLesson { it.copy(title = v) } },
                label = { Text("标题") },
                placeholder = { Text("例如：条件单忘撤") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = editing.content,
                onValueChange = { v -> viewModel.updateEditingLesson { it.copy(content = v) } },
                label = { Text("正文") },
                placeholder = { Text("当时怎么错的，下次怎么避…") },
                minLines = 10,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = { viewModel.saveEditingLesson { onBack() } },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("保存")
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
