package ru.gureev.feature.apps

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import ru.gureev.adb.AdbOutput
import ru.gureev.adb.ApkPackages
import ru.gureev.model.AndroidApp
import ru.gureev.model.Device
import ru.gureev.model.Tool
import ru.gureev.shared.Messages.message
import ru.gureev.shared.PackageNames
import ru.gureev.workbench.WorkbenchRuntime
import java.nio.file.Path
import kotlin.coroutines.coroutineContext

internal class AppsViewModel(
    private val runtime: WorkbenchRuntime,
    private val screenRunning: () -> Boolean,
) {
    private val appDetailsJobs = mutableMapOf<String, Job>()

    fun reset() {
        clearAppDetails()
        update { AppsState() }
    }

    fun runAppAction(action: AppAction, name: String) = runtime.run(action.title) {
        require(PackageNames.isValid(name)) { message("apps.invalidPackage") }
        val serial = runtime.readySerial()
        runtime.adb.lines(serial, action.arguments(name)).collect(runtime::append)
        if (action == AppAction.Disable || action == AppAction.Enable || action == AppAction.Uninstall) {
            clearAppDetails()
            loadApps(serial)
        }
    }

    fun refreshApps() {
        if (runtime.isBusy) return
        clearAppDetails()
        runtime.run(message("apps.listTask")) { loadApps(runtime.readySerial()) }
    }

    private suspend fun loadApps(serial: String) {
        update { copy(loading = true) }
        try {
            val query = listOf("shell", "pm", "list", "packages")
            val system = AdbOutput.parseApps(runtime.adb.text(serial, query + "-s"))
                .map(AndroidApp::packageName).toSet()
            val apps = AdbOutput.parseApps(runtime.adb.text(serial, query + "-U"), system)
            val disabled = AdbOutput.parseApps(runtime.adb.text(serial, query + "-d"))
                .mapTo(HashSet()) { it.packageName }
            if (runtime.state.device?.serial != serial || runtime.state.device?.ready != true) return
            val cachedNames = runtime.state.apps.entries.mapNotNull { app ->
                app.name?.let { app.packageName to it }
            }.toMap()
            val labels = try {
                withTimeoutOrNull(12_000) { runtime.adb.packageLabels(serial) }.orEmpty()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                runtime.logger.info("Could not read Android package labels: ${failure.javaClass.simpleName}")
                emptyMap()
            }
            val names = cachedNames + if (
                labels.isEmpty() && Tool.Scrcpy in runtime.state.paths && !screenRunning()
            ) {
                withTimeoutOrNull(12_000) { readAppNames(serial) }.orEmpty()
            } else {
                labels
            }
            if (runtime.state.device?.serial == serial && runtime.state.device?.ready == true) {
                val labelled = apps.map { app ->
                    app.copy(name = names[app.packageName], disabled = app.packageName in disabled)
                }.sortedBy { it.name?.lowercase() ?: it.packageName }
                update { copy(entries = labelled) }
            }
            loadAppIcons(serial)
        } finally {
            update { copy(loading = false) }
        }
    }

    private suspend fun loadAppIcons(serial: String) {
        update { copy(iconsLoading = true) }
        try {
            val icons = runtime.adb.packageIcons(serial)
            runtime.logger.info("Read ${icons.size} Android package icons")
            if (runtime.state.device?.serial == serial && runtime.state.device?.ready == true) {
                runtime.mutable.update { current ->
                    val packages = current.apps.entries.mapTo(HashSet(), AndroidApp::packageName)
                    current.copy(apps = current.apps.copy(icons = icons.filterKeys { it in packages }))
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            runtime.logger.info(
                "Could not read Android package icons: ${failure.message ?: failure.javaClass.simpleName}",
            )
        } finally {
            update { copy(iconsLoading = false) }
        }
    }

    fun loadAppDetails(packageName: String) {
        require(PackageNames.isValid(packageName)) { message("apps.invalidPackage") }
        val current = runtime.state
        if (
            packageName in current.apps.details ||
            packageName in current.apps.detailsLoading ||
            appDetailsJobs[packageName]?.isActive == true
        ) return
        val serial = current.device?.takeIf(Device::ready)?.serial ?: return
        update {
            copy(
                detailsLoading = detailsLoading + packageName,
                detailsErrors = detailsErrors - packageName,
            )
        }
        val job = runtime.scope.launch(start = CoroutineStart.LAZY) {
            try {
                val parsed = AdbOutput.parseAppDetails(
                    runtime.adb.text(serial, listOf("shell", "dumpsys", "package", packageName)),
                )
                val paths = try {
                    ApkPackages.paths(runtime.adb.text(serial, listOf("shell", "pm", "path", packageName)))
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    emptyList()
                }
                val details = parsed.copy(apkPaths = paths.ifEmpty { parsed.apkPaths })
                if (runtime.state.device?.serial == serial && runtime.state.device?.ready == true) {
                    update {
                        copy(
                            details = this.details + (packageName to details),
                            detailsErrors = detailsErrors - packageName,
                        )
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                if (runtime.state.device?.serial == serial) {
                    update {
                        copy(
                            detailsErrors = detailsErrors +
                                (packageName to (failure.message ?: failure.javaClass.simpleName)),
                        )
                    }
                }
            } finally {
                if (appDetailsJobs[packageName] == coroutineContext[Job]) {
                    appDetailsJobs.remove(packageName)
                    update { copy(detailsLoading = detailsLoading - packageName) }
                }
            }
        }
        appDetailsJobs[packageName] = job
        job.start()
    }

    private fun clearAppDetails() {
        appDetailsJobs.values.forEach { it.cancel() }
        appDetailsJobs.clear()
        update { copy(details = emptyMap(), detailsLoading = emptySet(), detailsErrors = emptyMap()) }
    }

    private suspend fun readAppNames(serial: String): Map<String, String> {
        repeat(2) { attempt ->
            try {
                return AdbOutput.parseAppNames(runtime.adb.mirror(serial, listOf("--list-apps")).toList())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                if (attempt == 0) delay(350)
                else runtime.logger.info("Could not read app names: ${failure.javaClass.simpleName}")
            }
        }
        return emptyMap()
    }

    fun importApks(selections: List<Path>) = runtime.run(message("apps.importTask")) {
        val serial = runtime.readySerial()
        val inputs = selections.distinct()
        val commands = withContext(Dispatchers.IO) {
            inputs.map { it.fileName.toString() to ApkPackages.installArgs(it) }
        }
        val failures = transferApks(serial, commands) { args ->
            runtime.adb.lines(serial, args).collect(runtime::append)
        }
        if (runtime.state.device?.serial == serial && runtime.state.device?.ready == true) {
            clearAppDetails()
            loadApps(serial)
        }
        check(failures == 0) { message("apps.importFailed", failures, inputs.size) }
    }

    fun exportApks(names: Set<String>, destination: Path) = runtime.run(message("apps.exportTask")) {
        val serial = runtime.readySerial()
        val packages = names.sorted()
        val failures = transferApks(serial, packages.map { it to it }) { name ->
            runtime.append(ApkPackages.export(runtime.adb, serial, name, destination).toString())
        }
        check(failures == 0) { message("apps.exportFailed", failures, packages.size) }
    }

    private suspend fun <T> transferApks(
        serial: String,
        items: List<Pair<String, T>>,
        transfer: suspend (T) -> Unit,
    ): Int {
        var failures = 0
        for ((label, item) in items) {
            check(runtime.readySerial() == serial) { message("device.changed") }
            runtime.append("── $label ──")
            try {
                transfer(item)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                failures++
                runtime.append(failure.message ?: failure.javaClass.simpleName)
            }
        }
        return failures
    }

    private fun update(transform: AppsState.() -> AppsState) {
        runtime.mutable.update { current -> current.copy(apps = current.apps.transform()) }
    }
}
