package io.github.romoo11.memoieum;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;

/** 앱을 열지 않아도 메모판을 잠깐 뒤에서 열어 위젯의 완료 반영, 날짜 넘김, 동기화를 처리합니다. */
public class WebJob extends JobService {
    private static final int SOON = 1, HOURLY = 2;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private Board board; private JobParameters job;

    private static JobInfo.Builder job(Context c, int id) { return new JobInfo.Builder(id, new ComponentName(c, WebJob.class)); }
    /** 잘못 눌렀을 때 취소할 시간을 두고 처리 */
    static void soon(Context c) { c.getSystemService(JobScheduler.class).schedule(job(c, SOON).setMinimumLatency(5000).setOverrideDeadline(12000).build()); }
    static void hourly(Context c) { JobScheduler s = c.getSystemService(JobScheduler.class); if (s.getPendingJob(HOURLY) == null) s.schedule(job(c, HOURLY).setPeriodic(3600000).build()); }
    static void stop(Context c) { c.getSystemService(JobScheduler.class).cancel(HOURLY); }

    @Override public boolean onStartJob(JobParameters p) {
        if (MainActivity.visible || Board.tooOld()) return false;                          // 열려 있는 메모판이 돌아올 때 직접 처리
        if (board != null) end(false);
        job = p;
        board = new Board(this, new Board.Host() {
            @Override public void idle() { ui.postDelayed(() -> end(false), 300); }
            @Override public void gone() { end(true); }
        });
        board.layout(0, 0, 720, 1280);
        board.loadUrl(Board.HOME);
        ui.postDelayed(timeout, 45000);
        return true;
    }
    private final Runnable timeout = () -> end(false);
    private void end(boolean retry) {
        ui.removeCallbacksAndMessages(null);
        if (board != null) { board.destroy(); board = null; }
        if (job != null) { jobFinished(job, retry); job = null; }
    }
    @Override public boolean onStopJob(JobParameters p) { job = null; end(false); return !Shared.pending(this).isEmpty(); }
}
