package org.carbure.app.features.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.carbure.app.BuildConfig
import org.carbure.app.R
import org.carbure.app.shared.theme.CarbureColors
import org.carbure.app.shared.theme.CarbureText

private object SplashLayout {
    val iconSize = 120.dp
    val progressBarWidth = 200.dp
    val loaderPadding = 40.dp
    val titlePadding = 10.dp
    val versionPadding = 5.dp
    const val INITIAL_SCALE = 0.8f
    const val FINAL_SCALE = 0.9f
    const val INITIAL_OPACITY = 0.5f
    const val ENTRANCE_DURATION_MS = 1200
}

/** Loading of the current month, with a retry on failure; [onReady] opens the app. */
@Composable
fun SplashScreen(onReady: () -> Unit, modifier: Modifier = Modifier, viewModel: SplashViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scale = remember { Animatable(SplashLayout.INITIAL_SCALE) }
    val opacity = remember { Animatable(SplashLayout.INITIAL_OPACITY) }
    val progress by animateFloatAsState(state.progress, label = "splashProgress")

    LaunchedEffect(Unit) {
        scale.animateTo(SplashLayout.FINAL_SCALE, tween(SplashLayout.ENTRANCE_DURATION_MS))
    }
    LaunchedEffect(Unit) {
        opacity.animateTo(1f, tween(SplashLayout.ENTRANCE_DURATION_MS))
    }
    val currentOnReady by rememberUpdatedState(onReady)
    LaunchedEffect(state.isReady) {
        if (state.isReady) currentOnReady()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CarbureColors.Pink)
            .statusBarsPadding()
            .navigationBarsPadding()
            .scale(scale.value)
            .alpha(opacity.value),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        SplashTitle()

        if (state.loadFailed) {
            FailureView(onRetry = viewModel::load)
        } else {
            LoaderView(progress = progress, message = state.message?.let { stringResource(it) })
        }

        Spacer(Modifier.weight(1f))
        Text(
            stringResource(R.string.credits),
            style = CarbureText.splashFooter,
            color = Color.White,
            modifier = Modifier.padding(SplashLayout.versionPadding),
        )
        Text(
            stringResource(R.string.build_format, BuildConfig.VERSION_CODE.toString()),
            style = CarbureText.splashBuild,
            color = Color.White,
            modifier = Modifier.padding(bottom = SplashLayout.versionPadding),
        )
    }
}

@Composable
private fun LoaderView(progress: Float, message: String?) {
    val progressLabel = stringResource(R.string.loading_progress_format, (progress * 100).toInt())
    val loadingLabel = stringResource(R.string.loading_data)
    Column(
        modifier = Modifier.padding(SplashLayout.loaderPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(SplashLayout.titlePadding),
    ) {
        CircularProgressIndicator(
            color = Color.White,
            modifier = Modifier.semantics { contentDescription = loadingLabel },
        )
        LinearProgressIndicator(
            progress = { progress },
            color = Color.White,
            trackColor = Color.White.copy(alpha = 0.3f),
            modifier = Modifier
                .width(SplashLayout.progressBarWidth)
                .padding(top = SplashLayout.versionPadding)
                .semantics { contentDescription = progressLabel },
        )
        if (message != null) {
            Text(
                message,
                style = CarbureText.splashFooter,
                color = Color.White,
                modifier = Modifier.padding(top = SplashLayout.versionPadding),
            )
        }
    }
}

@Composable
private fun FailureView(onRetry: () -> Unit) {
    Column(
        modifier = Modifier.padding(SplashLayout.loaderPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(SplashLayout.titlePadding),
    ) {
        Text(
            stringResource(R.string.load_failed),
            style = CarbureText.splashFooter,
            color = Color.White,
            textAlign = TextAlign.Center,
        )
        Button(
            onClick = onRetry,
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = CarbureColors.Pink),
        ) {
            Text(stringResource(R.string.retry), style = CarbureText.splashVersion)
        }
    }
}

/** The logo, the name and the version of the app. */
@Composable
private fun SplashTitle(modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Image(
            painter = painterResource(R.drawable.app_logo),
            contentDescription = null,
            modifier = Modifier.size(SplashLayout.iconSize),
        )
        Text(
            stringResource(R.string.app_name),
            style = CarbureText.splashTitle,
            color = Color.White,
            modifier = Modifier.padding(SplashLayout.titlePadding).semantics { heading() },
        )
        Text(
            stringResource(R.string.version_format, BuildConfig.VERSION_NAME),
            style = CarbureText.splashVersion,
            color = Color.White,
            modifier = Modifier.padding(SplashLayout.versionPadding),
        )
    }
}
