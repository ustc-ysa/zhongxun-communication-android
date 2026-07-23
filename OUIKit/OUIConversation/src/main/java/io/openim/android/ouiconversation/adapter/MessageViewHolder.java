package io.openim.android.ouiconversation.adapter;


import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.text.Spannable;
import android.text.TextUtils;
import android.text.method.LinkMovementMethod;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewStub;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;


import com.airbnb.lottie.LottieAnimationView;
import com.alibaba.android.arouter.launcher.ARouter;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.resource.bitmap.RoundedCorners;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import io.openim.android.ouiconversation.R;


import io.openim.android.ouiconversation.databinding.LayoutLoadingSmallBinding;
import io.openim.android.ouiconversation.databinding.LayoutMsgImgLeftBinding;
import io.openim.android.ouiconversation.databinding.LayoutMsgImgRightBinding;
import io.openim.android.ouiconversation.databinding.LayoutMsgTxtLeftBinding;
import io.openim.android.ouiconversation.databinding.LayoutMsgTxtRightBinding;
import io.openim.android.ouiconversation.ui.ChatActivity;
import io.openim.android.ouiconversation.ui.PreviewMediaActivity;
import io.openim.android.ouiconversation.vm.CustomEmojiVM;
import io.openim.android.ouiconversation.widget.SendStateView;
import io.openim.android.ouiconversation.vm.ChatVM;
import io.openim.android.ouiconversation.ui.fragment.InputExpandFragment;
import io.openim.android.ouicore.adapter.RecyclerViewAdapter;
import io.openim.android.ouicore.base.BaseApp;
import io.openim.android.ouicore.base.vm.injection.Easy;
import io.openim.android.ouicore.entity.CallHistory;
import io.openim.android.ouicore.entity.GroupNotification;
import io.openim.android.ouicore.entity.MsgExpand;
import io.openim.android.ouicore.entity.MuteMemberNotification;
import io.openim.android.ouicore.ex.AtUser;
import io.openim.android.ouicore.im.IMUtil;
import io.openim.android.ouicore.net.bage.GsonHel;
import io.openim.android.ouicore.utils.ByteUtil;
import io.openim.android.ouicore.utils.Common;
import io.openim.android.ouicore.utils.Constants;
import io.openim.android.ouicore.utils.GetFilePathFromUri;
import io.openim.android.ouicore.utils.L;
import io.openim.android.ouicore.utils.MediaFileUtil;
import io.openim.android.ouicore.utils.OnDedrepClickListener;
import io.openim.android.ouicore.utils.Routes;
import io.openim.android.ouicore.utils.TimeUtil;
import io.openim.android.ouicore.vm.ForwardVM;
import io.openim.android.ouicore.vm.GroupVM;
import io.openim.android.ouicore.vm.SelectTargetVM;
import io.openim.android.ouicore.vm.PreviewMediaVM;
import io.openim.android.ouicore.voice.SPlayer;
import io.openim.android.ouicore.voice.listener.PlayerListener;
import io.openim.android.ouicore.voice.player.SMediaPlayer;
import io.openim.android.ouicore.widget.AvatarImage;
import io.openim.android.ouicore.widget.FileDownloadView;
import io.openim.android.ouicore.widget.PlaceHolderDrawable;
import io.openim.android.sdk.enums.ConversationType;
import io.openim.android.sdk.enums.MessageStatus;
import io.openim.android.sdk.enums.MessageType;
import io.openim.android.sdk.models.AttachedInfoElem;
import io.openim.android.sdk.models.CardElem;
import io.openim.android.sdk.models.FileElem;
import io.openim.android.sdk.models.MergeElem;
import io.openim.android.sdk.models.Message;
import io.openim.android.sdk.models.QuoteElem;
import io.openim.android.sdk.models.RevokedInfo;
import io.openim.android.sdk.models.VideoElem;
import io.reactivex.exceptions.UndeliverableException;
import io.reactivex.observers.DisposableObserver;
import io.reactivex.plugins.RxJavaPlugins;

public class MessageViewHolder {
    public static RecyclerView.ViewHolder createViewHolder(@NonNull ViewGroup parent,
                                                           int viewType) {
        if (viewType == Constants.LOADING) return new LoadingView(parent);
        if (viewType == MessageType.PICTURE) return new IMGView(parent);
        if (viewType == MessageType.FILE) return new FileView(parent);
        if (viewType == MessageType.REVOKE_MESSAGE_NTF) return new NoticeView(parent);
        if (viewType == MessageType.GROUP_MUTED_NTF
            || viewType == MessageType.GROUP_CANCEL_MUTED_NTF
            || viewType == MessageType.GROUP_MEMBER_MUTED_NTF
            || viewType == MessageType.GROUP_MEMBER_CANCEL_MUTED_NTF)
            return new NoticeView(parent);
        if (viewType >= MessageType.NTF_BEGIN) return new NoticeView(parent);
        return new TXTView(parent);
    }

    public abstract static class MsgViewHolder extends RecyclerView.ViewHolder {
        protected RecyclerView recyclerView;
        protected MessageAdapter messageAdapter;

        protected PopupWindow popupWindow;
        protected Message message;
        private RecyclerViewAdapter adapter;
        protected ChatVM chatVM = BaseApp.inst().getVMByCache(ChatVM.class);

        private boolean leftIsInflated = false, rightIsInflated = false;
        private final ViewStub right;
        private final ViewStub left;

        public MsgViewHolder(ViewGroup itemView) {
            super(buildRoot(itemView));
            left = this.itemView.findViewById(R.id.left);
            right = this.itemView.findViewById(R.id.right);

            left.setOnInflateListener((stub, inflated) -> leftIsInflated = true);
            right.setOnInflateListener((stub, inflated) -> rightIsInflated = true);
        }

        public static View buildRoot(ViewGroup parent) {
            return LayoutInflater.from(parent.getContext()).inflate(R.layout.layout_msg, parent,
                false);
        }

        protected abstract int getLeftInflatedId();

        protected abstract int getRightInflatedId();

        protected abstract void bindLeft(View itemView, Message message);

        protected abstract void bindRight(View itemView, Message message);

        /**
         * 是否是自己发的消息
         */
        protected boolean isOwn = false;

        //绑定数据
        public void bindData(Message message, int position) {
            this.message = message;
            try {
                isOwn = getSendWay(message);
                if (isOwn) {
                    if (leftIsInflated) left.setVisibility(View.GONE);
                    if (rightIsInflated) right.setVisibility(View.VISIBLE);
                    if (!rightIsInflated) {
                        right.setLayoutResource(getRightInflatedId());
                        right.inflate();
                    }
                    bindRight(itemView, message);
                } else {
                    if (leftIsInflated) left.setVisibility(View.VISIBLE);
                    if (rightIsInflated) right.setVisibility(View.GONE);
                    if (!leftIsInflated) {
                        left.setLayoutResource(getLeftInflatedId());
                        left.inflate();
                    }
                    bindLeft(itemView, message);
                }
                unifiedProcess(position);
                // 长按弹出菜单
                itemView.setOnLongClickListener(v -> {
                    showMsgPopup(v);
                    return true;
                });
            } catch (Exception e) {
                e.printStackTrace();
            }
        }

        private void showMsgPopup(View anchor) {
            Context ctx = anchor.getContext();
            View popupView = LayoutInflater.from(ctx)
                .inflate(R.layout.layout_msg_popup, null);

            int width = (int) (148 * ctx.getResources().getDisplayMetrics().density + 0.5f);
            PopupWindow popupWindow = new PopupWindow(popupView, width,
                ViewGroup.LayoutParams.WRAP_CONTENT, true);
            popupWindow.setBackgroundDrawable(ctx.getResources().getDrawable(R.drawable.sty_msg_popup_bg));
            popupWindow.setOutsideTouchable(true);
            popupWindow.setElevation(16);
            popupWindow.setAnimationStyle(android.R.style.Animation_Dialog);

            TextView btnDelete = popupView.findViewById(R.id.btnDelete);
            TextView btnRevoke = popupView.findViewById(R.id.btnRevoke);
            View revokeDivider = popupView.findViewById(R.id.revokeDivider);

            // 撤回：仅自己的消息且在2分钟以内
            long now = System.currentTimeMillis();
            long sendTime = message.getSendTime();
            if (isOwn && (now - sendTime <= 2 * 60 * 1000)) {
                btnRevoke.setVisibility(View.VISIBLE);
                revokeDivider.setVisibility(View.VISIBLE);
                btnRevoke.setOnClickListener(v -> {
                    popupWindow.dismiss();
                    if (null != chatVM)
                        chatVM.revokeMessage(message);
                });
            } else {
                btnRevoke.setVisibility(View.GONE);
                revokeDivider.setVisibility(View.GONE);
            }

            btnDelete.setOnClickListener(v -> {
                popupWindow.dismiss();
                if (null != chatVM)
                    chatVM.deleteMessageFromLocalAndSvr(message);
            });

            popupView.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
            int popupHeight = popupView.getMeasuredHeight();

            int[] location = new int[2];
            anchor.getLocationOnScreen(location);

            int offsetX = location[0] + (anchor.getWidth() - width) / 2;
            int offsetY = location[1] - popupHeight - 12;

            popupWindow.showAtLocation(anchor, Gravity.NO_GRAVITY, offsetX, offsetY);
        }

        protected boolean getSendWay(Message message) {
            return message.getSendID().equals(BaseApp.inst().loginCertificate.userID);
        }

        /**
         * 统一处理
         */
        protected void unifiedProcess(int position) {
            MsgExpand msgExpand = (MsgExpand) message.getExt();
            hFirstItem(position);

            hAvatar();
            hName();
            showTime(msgExpand);
            hSendState();
        }

        public void hFirstItem(int position) {
            View root = itemView.findViewById(R.id.root);
            root.setPadding(0, position == 0 ? Common.dp2px(15) : 0, 0, 0);
        }

        /**
         * 处理发送状态
         */
        private void hSendState() {
            if (isOwn) {
                SendStateView sendStateView = itemView.findViewById(R.id.sendState2);
                if (null == sendStateView) return;
                sendStateView.setOnClickListener(new OnDedrepClickListener() {
                    @Override
                    public void click(View v) {
                        chatVM.sendMsg(message, true);
                    }
                });
            }
        }

        /**
         * 处理名字
         */
        @SuppressLint("SetTextI18n")
        public void hName() {
            TextView nickName;
            if (isOwn) nickName = itemView.findViewById(R.id.nickName2);
            else nickName = itemView.findViewById(R.id.nickName);
            if (null != nickName) {
                nickName.setVisibility(View.VISIBLE);
                nickName.setMaxLines(1);
                nickName.setMaxEms(18);
                nickName.setEllipsize(TextUtils.TruncateAt.MIDDLE);

                boolean isSending = message.getStatus() == MessageStatus.SENDING;
                String time = TimeUtil.getTimeString(isSending ? System.currentTimeMillis() :
                    message.getSendTime());
                if (isSending || message.getSessionType() == ConversationType.SINGLE_CHAT) {
                    nickName.setText(time);
                } else nickName.setText(message.getSenderNickname() + "  " + time);
            }
        }

        /**
         * 处理头像
         */
        public void hAvatar() {
            AvatarImage avatarImage = itemView.findViewById(R.id.avatar);
            AvatarImage avatarImage2 = itemView.findViewById(R.id.avatar2);
            if (null != avatarImage) {
                avatarImage.load(message.getSenderFaceUrl(), message.getSenderNickname());
                AtomicBoolean isLongClick = new AtomicBoolean(false);
                avatarImage.setOnClickListener(v -> {
                    if (isLongClick.get()) {
                        isLongClick.set(false);
                        return;
                    }
                    ARouter.getInstance().build(Routes.Main.PERSON_DETAIL).withString(Constants.K_ID, message.getSendID()).withString(Constants.K_GROUP_ID, message.getGroupID()).navigation();
                });
            }
            if (null != avatarImage2) {
                avatarImage2.load(message.getSenderFaceUrl(), message.getSenderNickname());
                avatarImage2.setOnClickListener(v -> ARouter.getInstance().build(Routes.Main.PERSON_DETAIL).withString(Constants.K_ID, message.getSendID()).withString(Constants.K_GROUP_ID, message.getGroupID()).navigation());
            }
        }

        private void showTime(MsgExpand msgExpand) {
            TextView notice = itemView.findViewById(R.id.notice);
            if (msgExpand.isShowTime) {
                //显示时间
                String time = TimeUtil.getTimeString(message.getSendTime());
                notice.setVisibility(View.VISIBLE);
                notice.setText(time);
            } else notice.setVisibility(View.GONE);
        }

        public void bindRecyclerView(RecyclerView recyclerView) {
            this.recyclerView = recyclerView;
        }

        public void setMessageAdapter(MessageAdapter messageAdapter) {
            this.messageAdapter = messageAdapter;
        }

        /**
         * 预览图片或视频
         *
         * @param view
         * @param url           地址
         * @param firstFrameUrl 缩略图
         */
        public void toPreview(View view, String url, String firstFrameUrl) {
            view.setOnClickListener(v -> {
                PreviewMediaVM previewMediaVM = Easy.installVM(PreviewMediaVM.class);
                PreviewMediaVM.MediaData mediaData =
                    new PreviewMediaVM.MediaData(message.getClientMsgID());
                mediaData.mediaUrl = url;
                mediaData.isVideo = MediaFileUtil.isVideoType(url);
                mediaData.thumbnail = firstFrameUrl;
                previewMediaVM.preview(mediaData);
                view.getContext().startActivity(new Intent(view.getContext(),
                    PreviewMediaActivity.class));
            });
        }
    }


    //文件消息
    public static class FileView extends MessageViewHolder.MsgViewHolder {

        public FileView(ViewGroup parent) {
            super(parent);
        }

        @Override
        protected int getLeftInflatedId() {
            return R.layout.layout_msg_file_left;
        }

        @Override
        protected int getRightInflatedId() {
            return R.layout.layout_msg_file_right;
        }

        @Override
        protected void bindLeft(View itemView, Message message) {
            FileElem fileElem = message.getFileElem();
            TextView fileName = itemView.findViewById(R.id.fileName);
            TextView fileSize = itemView.findViewById(R.id.fileSize);
            FileDownloadView fileDownload = itemView.findViewById(R.id.fileDownload);

            fileName.setText(fileElem.getFileName());
            fileSize.setText(ByteUtil.bytes2kb(fileElem.getFileSize()));
            fileDownload.setRes(fileElem.getSourceUrl());
        }

        @Override
        protected void bindRight(View itemView, Message message) {
            FileElem fileElem = message.getFileElem();
            TextView fileName2 = itemView.findViewById(R.id.fileName2);
            TextView fileSize2 = itemView.findViewById(R.id.fileSize2);
            FileDownloadView fileDownload2 = itemView.findViewById(R.id.fileDownload2);
            SendStateView sendState2 = itemView.findViewById(R.id.sendState2);

            fileName2.setText(fileElem.getFileName());
            fileSize2.setText(ByteUtil.bytes2kb(fileElem.getFileSize()));

            // Sent files: use local path, no download needed
            String filePath = fileElem.getFilePath();
            if (!TextUtils.isEmpty(filePath)) {
                fileDownload2.setLocalFile(filePath);
            } else {
                // Fallback: use remote URL if local path is not available
                fileDownload2.setRes(fileElem.getSourceUrl());
                fileDownload2.completed();
            }

            // Update send state
            if (sendState2 != null) {
                sendState2.setSendState(message.getStatus());
            }
        }
    }

    //通知类消息（撤回、群通知等）
    public static class NoticeView extends RecyclerView.ViewHolder {
        TextView noticeText;

        public NoticeView(ViewGroup parent) {
            super(LayoutInflater.from(parent.getContext())
                .inflate(R.layout.layout_msg_notice, parent, false));
            noticeText = itemView.findViewById(R.id.noticeText);
        }

        public void bind(Message message) {
            String text = getNoticeMsgByMessage(message);
            noticeText.setText(text);
        }

        private String getNoticeMsgByMessage(Message message) {
            int type = message.getContentType();

            // 撤回消息
            if (type == MessageType.REVOKE_MESSAGE_NTF) {
                return getRevokeMsg(message);
            }

            // 群禁言通知
            if (type == MessageType.GROUP_MUTED_NTF
                || type == MessageType.GROUP_CANCEL_MUTED_NTF
                || type == MessageType.GROUP_MEMBER_MUTED_NTF
                || type == MessageType.GROUP_MEMBER_CANCEL_MUTED_NTF) {
                return getMuteMsg(message, type);
            }

            // 其他通知类型通用处理
            return getNotificationMsg(message);
        }

        private String getRevokeMsg(Message message) {
            try {
                MsgExpand msgExpand = (MsgExpand) message.getExt();
                if (msgExpand != null && msgExpand.revokedInfo != null) {
                    RevokedInfo info = msgExpand.revokedInfo;
                    String revokerName = info.getRevokerNickname();
                    if (TextUtils.isEmpty(revokerName)) {
                        revokerName = message.getSenderNickname();
                    }
                    if (TextUtils.isEmpty(revokerName)) {
                        revokerName = "";
                    }
                    String sourceSender = info.getSourceMessageSenderNickname();
                    if (TextUtils.isEmpty(sourceSender)) {
                        sourceSender = "";
                    }
                    if (info.getRevokerID() != null && info.getRevokerID().equals(info.getSourceMessageSendID())) {
                        return safeGetString(io.openim.android.ouicore.R.string.revoke_tips)
                            .replace("%1$s", revokerName);
                    } else {
                        return safeGetString(io.openim.android.ouicore.R.string.revoke_tips2)
                            .replace("%1$s", revokerName)
                            .replace("%2$s", sourceSender);
                    }
                }
            } catch (Exception ignored) {}
            String sender = message.getSenderNickname();
            if (TextUtils.isEmpty(sender)) sender = "";
            return safeGetString(io.openim.android.ouicore.R.string.revoke_tips)
                .replace("%1$s", sender);
        }

        private String getMuteMsg(Message message, int type) {
            try {
                if (type == MessageType.GROUP_MUTED_NTF
                    || type == MessageType.GROUP_CANCEL_MUTED_NTF) {
                    // 全员禁言/取消禁言
                    GroupNotification gn = GsonHel.fromJson(
                        message.getNotificationElem().getDetail(), GroupNotification.class);
                    String name = gn != null && gn.opUser != null ?
                        gn.opUser.getNickname() : message.getSenderNickname();
                    if (TextUtils.isEmpty(name)) name = "";
                    if (type == MessageType.GROUP_MUTED_NTF) {
                        return safeGetString(io.openim.android.ouicore.R.string.start_muted)
                            .replace("%1$s", name);
                    } else {
                        return safeGetString(io.openim.android.ouicore.R.string.close_muted)
                            .replace("%1$s", name);
                    }
                } else {
                    // 单人禁言/取消禁言
                    MuteMemberNotification mn = GsonHel.fromJson(
                        message.getNotificationElem().getDetail(),
                        MuteMemberNotification.class);
                    String opName = mn != null && mn.opUser != null ?
                        mn.opUser.getNickname() : "";
                    String mutedName = mn != null && mn.mutedUser != null ?
                        mn.mutedUser.getNickname() : "";
                    if (TextUtils.isEmpty(opName)) opName = message.getSenderNickname();
                    if (TextUtils.isEmpty(opName)) opName = "";
                    if (TextUtils.isEmpty(mutedName)) mutedName = "";
                    if (type == MessageType.GROUP_MEMBER_MUTED_NTF) {
                        String dur = mn != null ? formatDuration(mn.mutedSeconds) : "";
                        return safeGetString(io.openim.android.ouicore.R.string.Muted_group)
                            .replace("%1$s", mutedName)
                            .replace("%2$s", opName)
                            .replace("%3$s", dur);
                    } else {
                        return safeGetString(io.openim.android.ouicore.R.string.cancel_muted)
                            .replace("%1$s", mutedName)
                            .replace("%2$s", opName);
                    }
                }
            } catch (Exception ignored) {}
            return message.getNotificationElem() != null ?
                message.getNotificationElem().getDefaultTips() : "";
        }

        private String formatDuration(int seconds) {
            if (seconds <= 0) return "";
            if (seconds < 60) return seconds + "秒";
            if (seconds < 3600) return (seconds / 60) + "分钟";
            if (seconds < 86400) return (seconds / 3600) + "小时";
            return (seconds / 86400) + "天";
        }

        private String getNotificationMsg(Message message) {
            try {
                if (message.getNotificationElem() != null) {
                    String tips = message.getNotificationElem().getDefaultTips();
                    if (!TextUtils.isEmpty(tips)) return tips;
                }
            } catch (Exception ignored) {}
            return safeGetString(io.openim.android.ouicore.R.string.unsupported_type);
        }

        private String safeGetString(int resId) {
            try {
                return BaseApp.inst().getString(resId);
            } catch (Exception e) {
                return "";
            }
        }
    }

    //加载中...
    public static class LoadingView extends RecyclerView.ViewHolder {
        public LoadingView(ViewGroup parent) {
            super(LayoutLoadingSmallBinding.inflate(LayoutInflater.from(parent.getContext()),
                parent, false).getRoot());
        }
    }

    //文本消息
    public static class TXTView extends MessageViewHolder.MsgViewHolder {

        public TXTView(ViewGroup parent) {
            super(parent);
        }

        @Override
        protected int getLeftInflatedId() {
            return R.layout.layout_msg_txt_left;
        }

        @Override
        protected int getRightInflatedId() {
            return R.layout.layout_msg_txt_right;
        }

        @Override
        protected void bindLeft(View itemView, Message message) {
            LayoutMsgTxtLeftBinding v = LayoutMsgTxtLeftBinding.bind(itemView);
            v.avatar.load(message.getSenderFaceUrl(), message.getSenderNickname());
            String content = message.getTextElem() == null ?
                BaseApp.inst().getString(io.openim.android.ouicore.R.string.unsupported_type) : message.getTextElem().getContent();
            v.content.setText(content);
        }

        @Override
        protected void bindRight(View itemView, Message message) {
            LayoutMsgTxtRightBinding v = LayoutMsgTxtRightBinding.bind(itemView);
            v.avatar2.load(message.getSenderFaceUrl(), message.getSenderNickname());
            v.sendState2.setSendState(message.getStatus());
            String content = message.getTextElem() == null ?
                BaseApp.inst().getString(io.openim.android.ouicore.R.string.unsupported_type) : message.getTextElem().getContent();
            v.content2.setText(content);
        }
    }

    public static class IMGView extends MessageViewHolder.MsgViewHolder {

        public IMGView(ViewGroup itemView) {
            super(itemView);
        }

        @Override
        protected int getLeftInflatedId() {
            return R.layout.layout_msg_img_left;
        }

        @Override
        protected int getRightInflatedId() {
            return R.layout.layout_msg_img_right;
        }

        @Override
        protected void bindLeft(View itemView, Message message) {
            LayoutMsgImgLeftBinding v = LayoutMsgImgLeftBinding.bind(itemView);

            v.sendState.setSendState(message.getStatus());
            String url = loadIMG(v.content, message);
            toPreview(v.content, url, null);
        }

        private String loadIMG(ImageView img, Message message) {
            String url = message.getPictureElem().getSourcePicture().getUrl();
            int w = message.getPictureElem().getSourcePicture().getWidth();
            int h = message.getPictureElem().getSourcePicture().getHeight();
            scale(img, w, h);
            Glide.with(BaseApp.inst()).load(message.getPictureElem().getSnapshotPicture().getUrl()).placeholder(new PlaceHolderDrawable(BaseApp.inst())).error(io.openim.android.ouicore.R.mipmap.ic_chat_photo).fitCenter().transform(new RoundedCorners(15)).into(img);
            return url;
        }

        public void scale(View img, int sourceW, int sourceH) {
            int pictureWidth = Common.dp2px(180);
            int _trulyWidth;
            int _trulyHeight;
            if (sourceW == 0) {
                sourceW = 1;
            }
            if (sourceH == 0) {
                sourceH = 1;
            }
            if (pictureWidth > sourceW) {
                _trulyWidth = sourceW;
                _trulyHeight = sourceH;
            } else {
                _trulyWidth = pictureWidth;
                _trulyHeight = _trulyWidth * sourceH / sourceW;
            }
            ViewGroup.LayoutParams params = img.getLayoutParams();
            params.width = _trulyWidth;
            params.height = _trulyHeight;
            img.setLayoutParams(params);
        }

        @Override
        protected void bindRight(View itemView, Message message) {
            LayoutMsgImgRightBinding v = LayoutMsgImgRightBinding.bind(itemView);
            v.avatar2.load(message.getSenderFaceUrl(), message.getSenderNickname());
            v.videoPlay2.setVisibility(View.GONE);
            v.mask2.setVisibility(View.GONE);

            v.sendState2.setSendState(message.getStatus());
            String url = loadIMG(v.content2, message);
            toPreview(v.content2, url, null);
        }

    }
}
