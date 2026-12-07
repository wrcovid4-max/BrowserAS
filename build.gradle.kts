plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}

// CI aid: print the first Kotlin compiler errors as GitHub Actions annotations, so a failed build can be read without the full log.
run {
    var count = 0
    val listener = org.gradle.api.logging.StandardOutputListener { msg ->
        val t = msg.toString().trim()
        if (t.startsWith("e: ") && count < 12) {
            count++
            val clean = t.removePrefix("e: ").replace("file:///home/runner/work/", "").replace(Regex("^[^/]*/[^/]*/"), "")
            println("::error title=Kotlin error $count::" + clean.take(400))
        }
    }
    gradle.rootProject {
        logging.addStandardOutputListener(listener)
        logging.addStandardErrorListener(listener)
    }
}
