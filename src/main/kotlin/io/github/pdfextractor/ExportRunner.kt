package io.github.pdfextractor

import java.io.IOException

/**
 * Startet einen Export in einem eigenen Thread. Das Fenster bleibt bedienbar und darf minimiert werden; solange der
 * Export dauert, geht der Rechner nicht in den Ruhezustand.
 */
object ExportRunner {
    /** Wird bei jedem Fortschritt (Taskleiste) und einmal am Ende aufgerufen. */
    @Volatile var onTick: (JobState) -> Unit = {}

    @Synchronized
    fun start(req: ExportRequest, beforeReplace: () -> Unit): Boolean {
        if (JobBus.state.value is JobState.Running) return false
        JobBus.cancelFlag = false
        publish(JobState.Running(0f, Txt.get("starting"), System.currentTimeMillis()))
        // Großer Stapel: manche PDFs verschachteln Gliederung und Tags sehr tief
        Thread(null, { KeepAwake.during { run(req, beforeReplace) } }, "export", 32L * 1024 * 1024).start()
        return true
    }

    private fun publish(s: JobState) {
        JobBus.state.value = s
        runCatching { onTick(s) }
    }

    private fun run(req: ExportRequest, beforeReplace: () -> Unit) {
        val startedAt = (JobBus.state.value as? JobState.Running)?.startedAt ?: System.currentTimeMillis()
        val end = try {
            val r = Exporter.run(req, { f, m -> publish(JobState.Running(f, m, startedAt)) }, { JobBus.cancelFlag }, beforeReplace)
            val took = TimeFmt.format(System.currentTimeMillis() - startedAt)
            DebugLog.line("Finished after $took")
            val msg = Txt.get("done_message", r.pages, Txt.iso(r.file.path)) + (if (r.deleted) "\n" + Txt.get("done_deleted") else "") +
                "\n" + Txt.get("done_duration", Txt.num(took))
            JobState.Done(msg, r.file, r.deleted)
        } catch (e: CancelledException) {
            DebugLog.line("Export cancelled")
            JobState.Cancelled
        } catch (t: Throwable) {
            DebugLog.error("Export failed", t)
            JobState.Failed(when {
                t is UserException -> t.message!!
                t is OutOfMemoryError -> Txt.get("err_memory")
                t is IOException -> t.brief()
                else -> t.message ?: t.javaClass.simpleName
            })
        }
        publish(end)
    }
}
