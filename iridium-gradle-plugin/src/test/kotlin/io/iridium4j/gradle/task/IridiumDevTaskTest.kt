package io.iridium4j.gradle.task

import io.iridium4j.gradle.dsl.IridiumExtension
import org.gradle.api.GradleException
import org.gradle.api.internal.project.ProjectInternal
import org.gradle.testfixtures.ProjectBuilder
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class IridiumDevTaskTest {

    @Test
    fun defaultsJdwpDebugHostToLoopback() {
        val task = createDevTask { ext ->
            ext.dev {
                hotReload.set(false)
                debug.set(true)
            }
        }

        val command = task.buildCommand("/usr/bin/java", "Eclipse Adoptium")
        assertTrue(
            "-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=127.0.0.1:5005" in command,
            "Expected loopback JDWP bind, got: $command",
        )
    }

    @Test
    fun supportsCustomIpv4Ipv6AndWildcardDebugHost() {
        val ipv4Task = createDevTask { ext ->
            ext.dev {
                hotReload.set(false)
                debug.set(true)
                debugHost.set("0.0.0.0")
                debugPort.set(5006)
            }
        }
        assertTrue(
            "-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=0.0.0.0:5006" in
                ipv4Task.buildCommand("/usr/bin/java", "Eclipse Adoptium"),
        )

        val ipv6Task = createDevTask { ext ->
            ext.dev {
                hotReload.set(false)
                debug.set(true)
                debugHost.set("::1")
                debugPort.set(5007)
            }
        }
        assertTrue(
            "-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=[::1]:5007" in
                ipv6Task.buildCommand("/usr/bin/java", "Eclipse Adoptium"),
        )

        val bracketedIpv6Task = createDevTask { ext ->
            ext.dev {
                hotReload.set(false)
                debug.set(true)
                debugHost.set("[::1]")
                debugPort.set(5008)
            }
        }
        assertTrue(
            "-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=[::1]:5008" in
                bracketedIpv6Task.buildCommand("/usr/bin/java", "Eclipse Adoptium"),
        )

        val wildcardTask = createDevTask { ext ->
            ext.dev {
                hotReload.set(false)
                debug.set(true)
                debugHost.set("*")
            }
        }
        assertTrue(
            "-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=*:5005" in
                wildcardTask.buildCommand("/usr/bin/java", "Eclipse Adoptium"),
        )
    }

    @Test
    fun rejectsInvalidDebugHosts() {
        for (invalid in listOf("", "   ", "127.0.0.1,suspend=y", "127.0.0.1 8080", "127.0.0.1\t", "[::1", "::1]")) {
            val task = createDevTask { ext ->
                ext.dev {
                    hotReload.set(false)
                    debug.set(true)
                    debugHost.set(invalid)
                }
            }
            val ex = assertThrows(GradleException::class.java, {
                task.buildCommand("/usr/bin/java", "Eclipse Adoptium")
            }, "Expected GradleException for invalid debugHost='$invalid'")
            assertTrue(
                ex.message.orEmpty().contains("debugHost"),
                "Expected error message to mention debugHost, got: ${ex.message}",
            )
        }
    }

    @Test
    fun defaultDebugHostConventionOnStandaloneTask() {
        val project = ProjectBuilder.builder().build()
        val task = project.tasks.register("standaloneDev", IridiumDevTask::class.java) {
            mainClass.set("com.example.Main")
            hotReload.set(false)
            restartOnSchemaChange.set(false)
            debug.set(true)
            debugPort.set(5005)
            jvmArgs.set(emptyList())
            appArgs.set(emptyList())
        }.get()

        assertEquals("127.0.0.1", task.debugHost.get())
        assertTrue(
            "-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=127.0.0.1:5005" in
                task.buildCommand("/usr/bin/java", "Eclipse Adoptium"),
        )
    }

    private fun createDevTask(configure: (IridiumExtension) -> Unit): IridiumDevTask {
        val project = ProjectBuilder.builder().build() as ProjectInternal
        project.repositories.mavenLocal()
        project.repositories.mavenCentral()
        project.pluginManager.apply("io.iridium4j")
        val ext = project.extensions.getByType(IridiumExtension::class.java)
        configure(ext)
        project.evaluate()
        return project.tasks.named("iridiumDev", IridiumDevTask::class.java).get()
    }
}
