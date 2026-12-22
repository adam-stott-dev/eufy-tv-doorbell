package io.github.adamstottdev.eufytv.eufy

import java.io.File

/**
 * Node.js on 32-bit ARM TV boxes.
 *
 * The Node.js 24 runtime used on 64-bit boxes has no 32-bit build, so these
 * run Node.js 18 from the nodejs-mobile project (see app/build.gradle.kts).
 * bridge/build.mjs bundles the bridge so that it runs on both.
 */
object Node32 {

    /** Runs [script] and returns Node's exit code, or -1 if it could not start. Blocks until Node ends. */
    fun start(script: File, logFile: File, env: Map<String, String>): Int {
        System.loadLibrary("c++_shared")
        System.loadLibrary("node")
        System.loadLibrary("node32")
        logFile.parentFile?.mkdirs()
        val flat = env.flatMap { listOf(it.key, it.value) }.toTypedArray()
        return run(script.absolutePath, logFile.absolutePath, flat)
    }

    private external fun run(script: String, logFile: String, environment: Array<String>): Int
}
