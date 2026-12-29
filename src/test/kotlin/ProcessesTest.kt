package ru.gureev

import ru.gureev.adb.AndroidProcesses
import ru.gureev.model.AndroidProcess
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ProcessesTest {
    @Test
    fun parsesStructuredAndFallbackAndroidProcessLists() {
        val rich = AndroidProcesses.parse(
            """
            USER PID PPID VSZ RSS TTY STAT TIME NAME
            root 1 0 1200 100 ? S 00:00:01 init
            u0_a123 456 1 20480 4096 ? R 00:01:02 com.example.app
            system 789 1 4096 512 ? S 00:00:03 surface flinger
            """.trimIndent(),
        )
        assertEquals(listOf(1, 456, 789), rich.map(AndroidProcess::pid))
        assertEquals("com.example.app", rich[1].name)
        assertTrue(rich[1].isApp)
        assertEquals(4096L, rich[1].residentSizeKb)
        assertEquals("R", rich[1].state)
        assertEquals("surface flinger", rich[2].name)
        assertFalse(rich[2].isApp)

        val fallback = AndroidProcesses.parse(
            """
            USER PID PPID VSZ RSS WCHAN ADDR S NAME
            root 1 0 1200 100 0 0 S init
            shell 42 1 2048 256 0 0 R adbd
            """.trimIndent(),
        )
        assertEquals(listOf("init", "adbd"), fallback.map(AndroidProcess::name))
        assertEquals("S", fallback[0].state)
        assertEquals(null, fallback[0].terminal)
        assertTrue(AndroidProcesses.parse("ps: unknown option").isEmpty())
    }

    @Test
    fun buildsSafeProcessActionsAndCsvExport() {
        assertEquals(listOf("shell", "kill", "-TERM", "42"), AndroidProcesses.signalArgs(listOf(42), false))
        assertEquals(listOf("shell", "kill", "-KILL", "42", "84"), AndroidProcesses.signalArgs(listOf(42, 84, 42), true))
        assertEquals(listOf("shell", "renice", "-5", "-p", "42"), AndroidProcesses.priorityArgs(42, -5))
        assertFailsWith<IllegalArgumentException> { AndroidProcesses.signalArgs(listOf(0), false) }
        assertFailsWith<IllegalArgumentException> { AndroidProcesses.priorityArgs(42, 20) }

        val app = AndroidProcess("u0_a123", 42, 1, 100, 20, "?", "R", "00:00:01", "com.example.app:remote")
        assertEquals("com.example.app", app.packageName)
        assertEquals(
            listOf("shell", "am", "force-stop", "'com.example.app'"),
            AndroidProcesses.terminationArgs(app, false),
        )
        assertEquals(
            listOf("shell", "kill", "-KILL", "42"),
            AndroidProcesses.terminationArgs(app.copy(user = "shell", name = "adbd"), true),
        )

        val process = AndroidProcess("u0_a1", 42, 1, 100, 20, "?", "R", "00:00:01", "name, \"quoted\"")
        val csv = AndroidProcesses.csv(listOf(process))
        assertTrue(csv.startsWith("USER,PID,PPID,VSZ_KB,RSS_KB,TTY,STATE,CPU_TIME,NAME"))
        assertTrue(csv.contains("\"name, \"\"quoted\"\"\""))
    }
}
