package io.openim.android.ouicore.widget;

import android.content.Context;
import android.graphics.Color;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.RelativeLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.liulishuo.okdownload.DownloadTask;
import com.liulishuo.okdownload.OkDownload;
import com.liulishuo.okdownload.StatusUtil;
import com.liulishuo.okdownload.core.cause.EndCause;
import com.liulishuo.okdownload.core.cause.ResumeFailedCause;
import com.liulishuo.okdownload.core.listener.DownloadListener1;
import com.liulishuo.okdownload.core.listener.assist.Listener1Assist;
import com.mikhaellopez.circularprogressbar.CircularProgressBar;

import java.io.File;
import java.lang.ref.SoftReference;
import java.math.BigDecimal;

import io.openim.android.ouicore.R;
import io.openim.android.ouicore.utils.Common;
import io.openim.android.ouicore.utils.Constants;
import io.openim.android.ouicore.utils.GetFilePathFromUri;
import io.openim.android.ouicore.utils.MediaFileUtil;
import io.openim.android.ouicore.utils.OnDedrepClickListener;
import io.openim.android.ouicore.utils.OpenFileUtil;

public class FileDownloadView extends RelativeLayout {
    private ImageView res;
    private FrameLayout overlayContainer;
    private CircularProgressBar progressBar;
    private ImageView downBtn;
    private TextView progressText;
    private String targetUrl, fileName;
    private DownloadTask task;
    private DownloadListener1 downloadListener;
    public boolean completed = false;
    private boolean isLocalFile = false;
    private String localFilePath;
    private int currentProgress = 0;

    public FileDownloadView(Context context) {
        super(context);
        init();
    }

    public FileDownloadView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    void init() {
        // File type icon - fills the entire view
        res = new ImageView(getContext());
        RelativeLayout.LayoutParams resParams =
            new RelativeLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT);
        resParams.width = dp2px(48);
        resParams.height = dp2px(48);
        res.setLayoutParams(resParams);
        addView(res);

        // Overlay container - shown during download, hidden when complete or local
        overlayContainer = new FrameLayout(getContext());
        RelativeLayout.LayoutParams overlayParams =
            new RelativeLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT);
        overlayParams.width = dp2px(48);
        overlayParams.height = dp2px(48);
        overlayContainer.setLayoutParams(overlayParams);

        // Semi-transparent background for the overlay
        overlayContainer.setBackgroundColor(Color.argb(140, 0, 0, 0));

        // Circular progress bar - shows download progress
        progressBar = new CircularProgressBar(getContext(), null);
        FrameLayout.LayoutParams progressParams =
            new FrameLayout.LayoutParams(dp2px(36), dp2px(36));
        progressParams.gravity = Gravity.CENTER;
        progressBar.setLayoutParams(progressParams);
        progressBar.setProgressBarColor(ContextCompat.getColor(getContext(), R.color.theme));
        progressBar.setBackgroundProgressBarColor(Color.argb(60, 255, 255, 255));
        progressBar.setProgressBarWidth(2f);
        progressBar.setBackgroundProgressBarWidth(2f);
        progressBar.setProgress(0f);
        overlayContainer.addView(progressBar);

        // Progress text - shown in the center during download
        progressText = new TextView(getContext());
        FrameLayout.LayoutParams textParams =
            new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        textParams.gravity = Gravity.CENTER;
        progressText.setLayoutParams(textParams);
        progressText.setTextColor(Color.WHITE);
        progressText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9);
        progressText.setGravity(Gravity.CENTER);
        progressText.setVisibility(GONE);
        overlayContainer.addView(progressText);

        // Download icon - shown in the center when idle
        downBtn = new ImageView(getContext());
        FrameLayout.LayoutParams btnParams =
            new FrameLayout.LayoutParams(dp2px(18), dp2px(18));
        btnParams.gravity = Gravity.CENTER;
        downBtn.setLayoutParams(btnParams);
        downBtn.setImageResource(R.mipmap.ic_file_download);
        overlayContainer.addView(downBtn);

        addView(overlayContainer);

        setOnClickListener(new OnDedrepClickListener() {
            @Override
            public void click(View v) {
                if (isLocalFile) {
                    OpenFileUtil.openFile(getContext(), localFilePath);
                } else if (isCompleted()) {
                    OpenFileUtil.openFile(getContext(), Constants.File_DIR + fileName);
                } else {
                    if (getStatus() == StatusUtil.Status.RUNNING) {
                        task.cancel();
                    } else
                        download();
                }
            }
        });
    }

    private int dp2px(float dp) {
        return (int) (dp * getContext().getResources().getDisplayMetrics().density + 0.5f);
    }

    private void buildTask() {
        task =
            new DownloadTask.Builder(targetUrl, new File(Constants.File_DIR))
                .setFilename(fileName)
                .setMinIntervalMillisCallbackProcess(30).build();
        DownloadTask lastTask = OkDownload.with().downloadDispatcher().findSameTask(task);
        if (null != lastTask) {
            task = lastTask;
        }
    }

    private void buildDownloadListener() {
        downloadListener = new DownloadListener(this);
    }

    public void completed() {
        completed = true;
        overlayContainer.setVisibility(GONE);
    }

    private void download() {
        if (task.getListener() != null)
            downloadListener = (DownloadListener1) task.getListener();
        else
            buildDownloadListener();

        task.enqueue(downloadListener);
        // Switch to progress mode
        downBtn.setVisibility(GONE);
        progressText.setVisibility(VISIBLE);
        progressText.setText("0%");
    }

    private void updateProgressUI(int progress) {
        currentProgress = progress;
        if (overlayContainer.getVisibility() != VISIBLE) {
            overlayContainer.setVisibility(VISIBLE);
        }
        progressBar.setProgressWithAnimation(progress);

        // Show download icon when idle, progress text when downloading
        if (progress <= 0) {
            downBtn.setVisibility(VISIBLE);
            progressText.setVisibility(GONE);
        } else {
            downBtn.setVisibility(GONE);
            progressText.setVisibility(VISIBLE);
            progressText.setText(progress + "%");
        }

        if (progress >= 100) {
            completed();
        }
    }

    public void setDownBtn(boolean isDown) {
        if (isDown) {
            downBtn.setVisibility(GONE);
            progressText.setVisibility(VISIBLE);
            progressText.setText(currentProgress + "%");
        } else {
            downBtn.setVisibility(VISIBLE);
            progressText.setVisibility(GONE);
        }
    }

    public void setRes(String url) {
        isLocalFile = false;
        localFilePath = null;
        targetUrl = url;
        fileName = Common.md5(targetUrl) +
            "." + GetFilePathFromUri.getFileSuffix(targetUrl);
        if (MediaFileUtil.isZIP(url)) res.setImageResource(R.mipmap.ic_file_zip);
        else if (MediaFileUtil.isWord(url)) res.setImageResource(R.mipmap.ic_file_word);
        else if (MediaFileUtil.isPPT(url)) res.setImageResource(R.mipmap.ic_file_ppt);
        else if (MediaFileUtil.isPDF(url)) res.setImageResource(R.mipmap.ic_file_pdf);
        else if (MediaFileUtil.isExcel(url)) res.setImageResource(R.mipmap.ic_file_excel);
        else res.setImageResource(R.mipmap.ic_file_unknown);

        buildTask();

        if (isCompleted()) {
            overlayContainer.setVisibility(GONE);
        } else {
            currentProgress = 0;
            overlayContainer.setVisibility(VISIBLE);
            progressBar.setProgress(0f);
            // Show download icon in idle state
            downBtn.setVisibility(VISIBLE);
            progressText.setVisibility(GONE);
        }

        if (getStatus() == StatusUtil.Status.RUNNING
            || getStatus() == StatusUtil.Status.PENDING) {
            setDownBtn(true);
            if (task.getListener() != null) {
                ((DownloadListener) task.getListener()).replaceUpdateView(this);
            }
        }
    }

    public void setLocalFile(String filePath) {
        isLocalFile = true;
        localFilePath = filePath;
        if (MediaFileUtil.isZIP(filePath)) res.setImageResource(R.mipmap.ic_file_zip);
        else if (MediaFileUtil.isWord(filePath)) res.setImageResource(R.mipmap.ic_file_word);
        else if (MediaFileUtil.isPPT(filePath)) res.setImageResource(R.mipmap.ic_file_ppt);
        else if (MediaFileUtil.isPDF(filePath)) res.setImageResource(R.mipmap.ic_file_pdf);
        else if (MediaFileUtil.isExcel(filePath)) res.setImageResource(R.mipmap.ic_file_excel);
        else res.setImageResource(R.mipmap.ic_file_unknown);
        overlayContainer.setVisibility(GONE);
    }

    public boolean isCompleted() {
        return completed = getStatus() == StatusUtil.Status.COMPLETED;
    }

    StatusUtil.Status getStatus() {
        return StatusUtil.getStatus(targetUrl, Constants.File_DIR, fileName);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
    }

    private static class DownloadListener extends DownloadListener1 {
        SoftReference<FileDownloadView> softReference;

        public DownloadListener(FileDownloadView fileDownloadView) {
            this.softReference = new SoftReference<>(fileDownloadView);
        }

        public void replaceUpdateView(FileDownloadView fileDownloadView) {
            this.softReference.clear();
            this.softReference = new SoftReference<>(fileDownloadView);
        }

        @Override
        public void taskStart(@NonNull DownloadTask task,
                              @NonNull Listener1Assist.Listener1Model model) {
            if (null != softReference.get())
                softReference.get().setDownBtn(true);
        }

        @Override
        public void retry(@NonNull DownloadTask task, @NonNull ResumeFailedCause cause) {
        }

        @Override
        public void connected(@NonNull DownloadTask task, int blockCount, long currentOffset,
                              long totalLength) {
            if (null != softReference.get())
                softReference.get().setDownBtn(true);
        }

        @Override
        public void progress(@NonNull DownloadTask task, long currentOffset, long totalLength) {
            int current =
                BigDecimal.valueOf(currentOffset).divide(BigDecimal.valueOf(totalLength), 2,
                    BigDecimal.ROUND_HALF_UP).multiply(BigDecimal.valueOf(100)).intValue();
            if (null != softReference.get()) {
                softReference.get().updateProgressUI(current);
            }
        }

        @Override
        public void taskEnd(@NonNull DownloadTask task, @NonNull EndCause cause,
                            @Nullable Exception realCause,
                            @NonNull Listener1Assist.Listener1Model model) {
            if (cause == EndCause.COMPLETED) {
                if (null != softReference.get())
                    softReference.get().completed();
            } else {
                if (null != softReference.get())
                    softReference.get().setDownBtn(false);
            }
        }
    }
}
