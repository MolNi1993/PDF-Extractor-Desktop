/*
 * Windows-Starter: lädt die mitgelieferte Java-Laufzeit in den eigenen Prozess und ruft die Hauptklasse auf.
 * Dadurch heißt der Prozess PDFExtractor.exe, und Taskleiste und Task-Manager zeigen Name und Symbol des Programms.
 *
 * Das Manifest stellt die Zeichenkodierung des Prozesses auf UTF-8 (ab Windows 10 1903), damit Installationsordner
 * mit beliebigen Zeichen funktionieren.
 */
#include <windows.h>
#include <wchar.h>
#include <stdio.h>
#include <stdlib.h>
#include <shellapi.h>
#include "jni.h"

#define APP L"PDF Extractor"
#define PATHLEN 32768

typedef jint(JNICALL *CreateVM)(JavaVM **, void **, void *);

static int german(void) { return PRIMARYLANGID(GetUserDefaultUILanguage()) == LANG_GERMAN; }

static int fail(const wchar_t *en, const wchar_t *de, long code) {
    wchar_t msg[1024];
    _snwprintf(msg, 1023, L"%ls\n\n(%ld)", german() ? de : en, code);
    msg[1023] = 0;
    MessageBoxW(NULL, msg, APP, MB_ICONERROR | MB_OK);
    return 1;
}

/* Option in der Kodierung des Prozesses, wie die Java-Laufzeit sie erwartet */
static char *option(const wchar_t *fmt, const wchar_t *dir) {
    static wchar_t w[PATHLEN + 256];
    _snwprintf(w, PATHLEN + 255, fmt, dir);
    w[PATHLEN + 255] = 0;
    int n = WideCharToMultiByte(CP_ACP, 0, w, -1, NULL, 0, NULL, NULL);
    char *s = malloc(n);
    if (s) WideCharToMultiByte(CP_ACP, 0, w, -1, s, n, NULL, NULL);
    return s;
}

int WINAPI wWinMain(HINSTANCE inst, HINSTANCE prev, PWSTR cmd, int show) {
    static wchar_t dir[PATHLEN], path[PATHLEN + 64], data[PATHLEN];
    DWORD n = GetModuleFileNameW(NULL, dir, PATHLEN);
    if (n == 0 || n >= PATHLEN) return 1;
    *wcsrchr(dir, L'\\') = 0;

    _snwprintf(path, PATHLEN + 63, L"%ls\\runtime\\bin", dir);
    SetDllDirectoryW(path);
    _snwprintf(path, PATHLEN + 63, L"%ls\\runtime\\bin\\server\\jvm.dll", dir);
    HMODULE jvm = LoadLibraryExW(path, NULL, LOAD_WITH_ALTERED_SEARCH_PATH);
    if (!jvm) return fail(L"The program files are incomplete. Please install PDF Extractor again.",
                          L"Die Programmdateien sind unvollständig. Bitte PDF Extractor neu installieren.", GetLastError());
    CreateVM create = (CreateVM)(void *)GetProcAddress(jvm, "JNI_CreateJavaVM");
    if (!create) return fail(L"The Java runtime cannot be used.", L"Die Java-Laufzeit ist unbrauchbar.", GetLastError());

    /* Absturzberichte der Laufzeit in den Protokollordner statt neben die geöffnete Datei */
    n = GetEnvironmentVariableW(L"LOCALAPPDATA", data, PATHLEN);
    if (n == 0 || n >= PATHLEN) GetTempPathW(PATHLEN, data);

    JavaVMOption opt[9];
    int c = 0;
    opt[c++].optionString = option(L"-Djava.class.path=%ls\\app\\pdf-extractor.jar", dir);
    opt[c++].optionString = option(L"-Dpdfextractor.home=%ls", dir);
    opt[c++].optionString = option(L"-Dskiko.library.path=%ls\\app", dir);
    opt[c++].optionString = option(L"-Djna.boot.library.path=%ls\\app", dir);
    opt[c++].optionString = option(L"-XX:ErrorFile=%ls\\PDF Extractor\\logs\\jvm_%%p.txt", data);
    opt[c++].optionString = "-Djna.nosys=true";
    opt[c++].optionString = "-XX:MaxRAMPercentage=50";
    opt[c++].optionString = "-Xss2m";
    for (int i = 0; i < c; i++) if (!opt[i].optionString) return 1;

    JavaVMInitArgs args;
    args.version = JNI_VERSION_10;
    args.nOptions = c;
    args.options = opt;
    args.ignoreUnrecognized = JNI_TRUE;
    JavaVM *vm;
    JNIEnv *env;
    jint rc = create(&vm, (void **)&env, &args);
    if (rc != JNI_OK) return fail(L"The program could not be started (not enough memory?).",
                                  L"Das Programm konnte nicht gestartet werden (zu wenig Arbeitsspeicher?).", rc);

    int argc = 0;
    wchar_t **argv = CommandLineToArgvW(GetCommandLineW(), &argc);
    jclass str = (*env)->FindClass(env, "java/lang/String");
    jobjectArray list = (*env)->NewObjectArray(env, argc > 1 ? argc - 1 : 0, str, NULL);
    for (int i = 1; i < argc; i++)
        (*env)->SetObjectArrayElement(env, list, i - 1, (*env)->NewString(env, (const jchar *)argv[i], (jsize)wcslen(argv[i])));
    LocalFree(argv);

    jclass cls = (*env)->FindClass(env, "io/github/pdfextractor/MainKt");
    jmethodID entry = cls ? (*env)->GetStaticMethodID(env, cls, "main", "([Ljava/lang/String;)V") : NULL;
    if (!entry) return fail(L"The program files are incomplete. Please install PDF Extractor again.",
                            L"Die Programmdateien sind unvollständig. Bitte PDF Extractor neu installieren.", 0);
    (*env)->CallStaticVoidMethod(env, cls, entry, list);
    (*vm)->DetachCurrentThread(vm);
    (*vm)->DestroyJavaVM(vm); /* wartet, bis das Fenster geschlossen ist */
    return 0;
}
