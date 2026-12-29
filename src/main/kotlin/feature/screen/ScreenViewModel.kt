package ru.gureev.feature.screen

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.gureev.shared.Messages.message
import ru.gureev.workbench.Activity
import ru.gureev.workbench.WorkbenchRuntime
import java.nio.file.Path

internal class ScreenViewModel(private val runtime: WorkbenchRuntime) {
    private var screenJob: Job? = null

    fun isRunning(): Boolean = screenJob?.isActive == true

    fun startScreen(control: Boolean, audio: Boolean, recording: Path? = null) {
        if (isRunning()) return
        runtime.mutable.update {
            it.copy(
                screen = it.screen.copy(
                    activity = Activity.Running(message("screen.opening")),
                    output = "",
                    processId = null,
                    ready = false,
                    detached = !it.screen.embeddingSupported,
                ),
            )
        }
        screenJob = runtime.scope.launch {
            try {
                val args = buildList {
                    addAll(listOf("--window-title", message("screen.windowTitle")))
                    if (control) {
                        addAll(listOf("--mouse=sdk", "--keyboard=sdk"))
                    } else {
                        add("--no-control")
                    }
                    if (!audio) add("--no-audio")
                    recording?.let { addAll(listOf("--record", it.toString())) }
                }
                runtime.adb.mirror(runtime.readySerial(), args, onStart = { process ->
                    runtime.mutable.update { it.copy(screen = it.screen.copy(processId = process.pid())) }
                }).collect { line ->
                    val opened = isScreenFrameLine(line)
                    runtime.mutable.update {
                        it.copy(
                            screen = it.screen.copy(
                                activity = if (opened) {
                                    Activity.Running(message("screen.opened"))
                                } else {
                                    it.screen.activity
                                },
                                ready = it.screen.ready || opened,
                                output = (it.screen.output + line + "\n").takeLast(MAX_SCREEN_OUTPUT),
                            ),
                        )
                    }
                }
                runtime.mutable.update {
                    it.copy(screen = it.screen.copy(activity = Activity.Done(message("screen.finished"))))
                }
            } catch (cancelled: CancellationException) {
                runtime.mutable.update { it.copy(screen = it.screen.copy(activity = Activity.Idle)) }
                throw cancelled
            } catch (failure: Exception) {
                val failed = runtime.failed("scrcpy", failure)
                runtime.mutable.update { it.copy(screen = it.screen.copy(activity = failed)) }
            } finally {
                runtime.mutable.update {
                    it.copy(
                        screen = it.screen.copy(
                            processId = null,
                            ready = false,
                            detached = !it.screen.embeddingSupported,
                        ),
                    )
                }
            }
        }
    }

    fun attachScreen() {
        if (runtime.state.screenActive && runtime.state.screen.embeddingSupported) {
            runtime.mutable.update { it.copy(screen = it.screen.copy(detached = false)) }
        }
    }

    fun detachScreen() {
        if (runtime.state.screenActive) {
            runtime.mutable.update { it.copy(screen = it.screen.copy(detached = true)) }
        }
    }

    fun stopScreen() {
        screenJob?.cancel()
    }

    fun screenshot(target: Path) = runtime.run(message("screen.screenshot")) {
        runtime.adb.export(runtime.readySerial(), listOf("exec-out", "screencap", "-p"), target)
        runtime.append(target.toString())
    }

    private companion object {
        const val MAX_SCREEN_OUTPUT = 25_000
    }
}
