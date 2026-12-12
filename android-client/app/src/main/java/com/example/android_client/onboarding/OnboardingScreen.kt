package com.example.android_client.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.android_client.core.AppContainer

/** First-run wizard: welcome, goal, sleep/work schedule, permissions. Runs once per account. */
@Composable
fun OnboardingScreen(userId: String, container: AppContainer, onFinish: () -> Unit) {
    val viewModel: OnboardingViewModel = viewModel(key = "onboarding-$userId") { OnboardingViewModel(container, userId) }
    val draft by viewModel.draft.collectAsState()

    if (draft.finished) {
        onFinish()
        return
    }

    BackHandler { viewModel.back() }

    Scaffold { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (draft.step > 0) {
                    IconButton(onClick = { viewModel.back() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                } else {
                    Spacer(Modifier.size(48.dp))
                }
                Spacer(Modifier.width(8.dp))
                StepDots(draft.step)
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
            ) {
                Spacer(Modifier.height(8.dp))
                when (draft.step) {
                    0 -> WelcomeStep(onNext = viewModel::next)
                    1 -> GoalStep(draft.goalActivity, onSelect = viewModel::selectGoal)
                    2 -> ScheduleStep(
                        bedtime = draft.bedtime, wakeTime = draft.wakeTime, work = draft.work,
                        onBedtimeChange = viewModel::setBedtime, onWakeTimeChange = viewModel::setWakeTime,
                        onWorkChange = viewModel::setWork,
                    )
                    3 -> PermissionsStep(onFinish = viewModel::finish)
                }
                Spacer(Modifier.height(16.dp))
            }
            if (draft.step in 1..2) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp)) {
                    Button(onClick = viewModel::next, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("Next") }
                }
            }
        }
    }
}

@Composable
private fun StepDots(step: Int) {
    Row(Modifier.height(IntrinsicSize.Min)) {
        repeat(ONBOARDING_STEPS) { index ->
            Spacer(Modifier.width(if (index == 0) 0.dp else 6.dp))
            val active = index == step
            Box(
                Modifier.width(if (active) 20.dp else 8.dp).height(8.dp),
            ) {
                Surface(
                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier.fillMaxSize(),
                ) {}
            }
        }
    }
}
