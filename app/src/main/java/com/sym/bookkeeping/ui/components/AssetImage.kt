package com.sym.bookkeeping.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.io.File

@Composable
fun AssetImage(
    assetPath: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.FillWidth
) {
    val context = LocalContext.current
    val bitmap = remember(assetPath) {
        runCatching {
            context.assets.open(assetPath).use { input ->
                BitmapFactory.decodeStream(input)?.asImageBitmap()
            }
        }.getOrNull()
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            modifier = modifier.fillMaxWidth(),
            contentScale = contentScale
        )
    }
}

/**
 * 交易 K 线截图：先读 assets/[path]，再读 filesDir/[path]。
 */
@Composable
fun TradeChartImage(
    relativePath: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.FillWidth
) {
    if (relativePath.isBlank()) return
    val context = LocalContext.current
    val bitmap = remember(relativePath) {
        runCatching {
            context.assets.open(relativePath).use { input ->
                BitmapFactory.decodeStream(input)
            }
        }.getOrNull()?.asImageBitmap()
            ?: runCatching {
                val file = File(context.filesDir, relativePath)
                if (file.isFile) BitmapFactory.decodeFile(file.absolutePath) else null
            }.getOrNull()?.asImageBitmap()
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            modifier = modifier.fillMaxWidth(),
            contentScale = contentScale
        )
    }
}

/** 多图左右滑动；单图时退化为普通展示。 */
@Composable
fun TradeChartPager(
    relativePaths: List<String>,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.FillWidth
) {
    val paths = relativePaths.map { it.trim() }.filter { it.isNotBlank() }
    if (paths.isEmpty()) return
    if (paths.size == 1) {
        TradeChartImage(
            relativePath = paths.first(),
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale
        )
        return
    }
    val context = LocalContext.current
    val aspects = remember(paths) {
        paths.map { chartAspect(context, it) }
    }
    val pagerState = rememberPagerState(pageCount = { paths.size })
    val aspect = aspects[pagerState.currentPage.coerceIn(0, aspects.lastIndex)]
    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 180.dp)
                .aspectRatio(aspect)
        ) { page ->
            TradeChartImage(
                relativePath = paths[page],
                contentDescription = "$contentDescription (${page + 1}/${paths.size})",
                modifier = Modifier.fillMaxWidth(),
                contentScale = contentScale
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
        ) {
            repeat(paths.size) { index ->
                val selected = pagerState.currentPage == index
                Box(
                    modifier = Modifier
                        .size(if (selected) 8.dp else 6.dp)
                        .background(
                            color = if (selected) Color(0xFF0F6E56) else Color(0xFFB7C4BE),
                            shape = CircleShape
                        )
                )
            }
        }
    }
}

private fun chartAspect(context: Context, relativePath: String): Float {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    val fromAsset = runCatching {
        context.assets.open(relativePath).use { BitmapFactory.decodeStream(it, null, opts) }
        opts.outWidth to opts.outHeight
    }.getOrNull()
    val size = fromAsset?.takeIf { it.first > 0 && it.second > 0 }
        ?: runCatching {
            BitmapFactory.decodeFile(File(context.filesDir, relativePath).absolutePath, opts)
            opts.outWidth to opts.outHeight
        }.getOrNull()
    if (size == null || size.first <= 0 || size.second <= 0) return 9f / 16f
    return (size.first.toFloat() / size.second.toFloat()).coerceIn(0.35f, 2.5f)
}
