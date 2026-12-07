plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}

// CI aid: print the first Kotlin compiler errors and the failing task as GitHub Actions annotations, so a failed build can be read without the full log.
run {
    var count = 0
    val listener = org.gradle.api.logging.StandardOutputListener { msg ->
        val t = msg.toString().trim()
        if ((t.startsWith("e: ") || t.contains("error:") || t.startsWith("ERROR:")) && count < 12) {
            count++
            println("::error title=Build error $count::" + t.replace("file:///home/runner/work/", "").take(450))
        }
    }
    runCatching {
        val out = (gradle as org.gradle.api.internal.GradleInternal).services.get(org.gradle.internal.logging.LoggingOutputInternal::class.java)
        out.addStandardOutputListener(listener)
        out.addStandardErrorListener(listener)
    }
    runCatching {
        gradle.addListener(object : org.gradle.api.execution.TaskExecutionListener {
            override fun beforeExecute(task: org.gradle.api.Task) {}
            override fun afterExecute(task: org.gradle.api.Task, state: org.gradle.api.tasks.TaskState) {
                val f = state.failure ?: return
                println("::error title=Task failed ${task.path}::" + generateSequence<Throwable>(f) { it.cause }.mapNotNull { it.message }.joinToString(" <- ").take(900))
            }
        })
    }
}
