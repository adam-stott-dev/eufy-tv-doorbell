// Starts Node.js in this process on 32-bit ARM. The node-bridge library does
// this on 64-bit ARM, but it has no 32-bit build. See Node32.kt.
#include <android/log.h>
#include <dlfcn.h>
#include <fcntl.h>
#include <jni.h>
#include <unistd.h>

#include <cstdlib>
#include <string>
#include <vector>

#define LOG_E(...) __android_log_print(ANDROID_LOG_ERROR, "Node32", __VA_ARGS__)

namespace {

std::string toString(JNIEnv* env, jstring s) {
    const char* chars = env->GetStringUTFChars(s, nullptr);
    std::string out(chars ? chars : "");
    if (chars) env->ReleaseStringUTFChars(s, chars);
    return out;
}

}  // namespace

/** Runs a script and returns Node's exit code, or -1 if Node could not be started. Blocks until Node ends. */
extern "C" JNIEXPORT jint JNICALL
Java_io_github_adamstottdev_eufytv_eufy_Node32_run(
    JNIEnv* env, jobject, jstring script, jstring logFile, jobjectArray environment) {
    // node::Start(int, char**). Looked up by name so the build doesn't need Node's headers.
    using StartFn = int (*)(int, char**);
    void* lib = dlopen("libnode.so", RTLD_NOW);
    auto start = lib ? reinterpret_cast<StartFn>(dlsym(lib, "_ZN4node5StartEiPPc")) : nullptr;
    if (!start) {
        LOG_E("Can't find Node: %s", dlerror());
        return -1;
    }

    const int count = env->GetArrayLength(environment);
    for (int i = 0; i + 1 < count; i += 2) {
        auto key = static_cast<jstring>(env->GetObjectArrayElement(environment, i));
        auto value = static_cast<jstring>(env->GetObjectArrayElement(environment, i + 1));
        setenv(toString(env, key).c_str(), toString(env, value).c_str(), 1);
        env->DeleteLocalRef(key);
        env->DeleteLocalRef(value);
    }

    // An app's stdout and stderr go nowhere by default; send Node's to its log file.
    const int fd = open(toString(env, logFile).c_str(), O_WRONLY | O_CREAT | O_APPEND | O_CLOEXEC, 0600);
    if (fd >= 0) {
        dup2(fd, STDOUT_FILENO);
        dup2(fd, STDERR_FILENO);
        close(fd);
    }

    // Node expects its arguments next to each other in memory, as a real command line has them.
    const std::string program = "node";
    const std::string path = toString(env, script);
    chdir(path.substr(0, path.rfind('/')).c_str());
    std::vector<char> args;
    args.insert(args.end(), program.c_str(), program.c_str() + program.size() + 1);
    args.insert(args.end(), path.c_str(), path.c_str() + path.size() + 1);
    char* argv[] = {args.data(), args.data() + program.size() + 1, nullptr};
    return start(2, argv);
}
