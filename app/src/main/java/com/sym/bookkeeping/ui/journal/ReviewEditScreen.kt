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
fun ReviewEditScreen(
    reviewId: Long?,
    viewModel: TradeViewModel,
    onBack: () -> Unit
) {
    val editing by viewModel.editingReview.collectAsStateWithLifecycle()
    val creating = reviewId == null || reviewId == 0L

    LaunchedEffect(reviewId) {
        if (creating || reviewId == null) {
            viewModel.startCreateReview()
        } else {
            viewModel.loadReviewForEdit(reviewId)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (creating) "新增复盘" else "编辑复盘") },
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
                text = "记大盘、情绪和板块。单票推荐请用「跟踪日志」",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = editing.title,
                onValueChange = { v -> viewModel.updateEditingReview { it.copy(title = v) } },
                label = { Text("标题") },
                placeholder = { Text("例如：2026-12-14 盘面复盘") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = editing.content,
                onValueChange = { v -> viewModel.updateEditingReview { it.copy(content = v) } },
                label = { Text("正文") },
                placeholder = { Text("指数、涨停质量、龙头和明天怎么做…") },
                minLines = 10,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = { viewModel.saveEditingReview { onBack() } },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("保存")
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
