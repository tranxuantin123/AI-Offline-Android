package com.example.aioffline.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/*
 * A05.57: the screen's state is only changed on the main thread.
 *
 * On the phone, coroutines of the composition already run on the main thread. Compose's test framework runs them on an
 * unconfined dispatcher instead: after withContext(Dispatchers.IO) the rest of the coroutine ran on the IO thread, so the
 * chat list changed there while the main thread was measuring it (IndexOutOfBoundsException in LazyColumn, the UI tests
 * that failed now and then). Naming the main thread makes both run the same way.
 */

/** rememberCoroutineScope() whose coroutines always go on on the main thread. */
@Composable
fun rememberMainScope(): CoroutineScope = rememberCoroutineScope { Dispatchers.Main }

/** LaunchedEffect whose block goes on on the main thread after work on another thread (see [rememberMainScope]). */
@Composable
fun MainEffect(vararg keys: Any?, block: suspend CoroutineScope.() -> Unit) {
    LaunchedEffect(*keys) { withContext(Dispatchers.Main) { block() } }
}
