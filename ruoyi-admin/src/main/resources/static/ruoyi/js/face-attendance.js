/* Camera and multipart transport shared by the attendance and enrollment pages. */
const faceAttendance = (function () {
    'use strict';

    const video = document.getElementById('faceVideo');

    function camera(onReady, onStop) {
        const startButton = document.getElementById('startCamera');
        const stopButton = document.getElementById('stopCamera');
        const status = document.getElementById('cameraStatus');
        let session = null;

        function stop(message) {
            if (!session) return;
            session.abort();
            session = null;
            if (video.srcObject) {
                video.srcObject.getTracks().forEach(function (track) { track.stop(); });
                video.srcObject = null;
            }
            startButton.disabled = false;
            stopButton.disabled = true;
            status.textContent = message || '摄像头已关闭';
            onStop();
        }

        async function start() {
            if (session) return;
            if (!navigator.mediaDevices || !navigator.mediaDevices.getUserMedia || !window.AbortController) {
                status.textContent = '请使用支持摄像头的浏览器，并通过 HTTPS 或 localhost 打开页面。';
                return;
            }
            session = new AbortController();
            const signal = session.signal;
            startButton.disabled = true;
            stopButton.disabled = false;
            status.textContent = '正在请求摄像头权限…';
            try {
                const stream = await navigator.mediaDevices.getUserMedia({
                    video: {width: {ideal: 640}, height: {ideal: 480}},
                    audio: false
                });
                if (signal.aborted) {
                    stream.getTracks().forEach(function (track) { track.stop(); });
                    return;
                }
                video.srcObject = stream;
                stream.getVideoTracks()[0].addEventListener('ended', function () {
                    if (!signal.aborted) stop('摄像头已断开。');
                }, {once: true});
                await video.play();
                if (signal.aborted) return;
                status.textContent = '摄像头已开启';
                onReady(signal);
            } catch (error) {
                if (signal.aborted) return;
                const message = error.name === 'NotAllowedError' ? '未获得摄像头权限，请检查浏览器设置。' :
                    error.name === 'NotFoundError' ? '未检测到可用摄像头。' : '无法开启摄像头，请检查设备后重试。';
                stop(message);
            }
        }

        stopButton.addEventListener('click', function () { stop(); });
        window.addEventListener('pagehide', function () { stop(); });
        document.addEventListener('visibilitychange', function () {
            if (document.hidden) stop();
        });
        // RuoYi switches internal tabs by hiding the iframe rather than unloading it.
        const frame = window.frameElement;
        if (frame) {
            new MutationObserver(function () {
                const style = frame.ownerDocument.defaultView.getComputedStyle(frame);
                if (style.display === 'none' || style.visibility === 'hidden') stop();
            }).observe(frame, {attributes: true, attributeFilter: ['style', 'class']});
        }
        return {start: start, stop: stop};
    }

    async function capture() {
        if (!video.videoWidth || !video.videoHeight || video.readyState < 2) {
            throw new Error('摄像头画面尚未就绪，请重试。');
        }
        const canvas = document.createElement('canvas');
        const scale = Math.min(1, 1280 / Math.max(video.videoWidth, video.videoHeight));
        canvas.width = Math.max(1, Math.round(video.videoWidth * scale));
        canvas.height = Math.max(1, Math.round(video.videoHeight * scale));
        canvas.getContext('2d').drawImage(video, 0, 0, canvas.width, canvas.height);
        const blob = await new Promise(function (resolve) { canvas.toBlob(resolve, 'image/jpeg', 0.85); });
        if (!blob) throw new Error('未能生成照片，请重试。');
        return blob;
    }

    async function submit(action, image, signal, account) {
        const form = new FormData();
        form.append('file', image, 'sample.jpg');
        if (account) form.append('person_id', account);
        const headers = {'X-Requested-With': 'XMLHttpRequest', Accept: 'application/json'};
        const csrf = document.querySelector('meta[name="csrf-token"]');
        if (csrf && csrf.content) headers['X-CSRF-Token'] = csrf.content;
        let response;
        try {
            response = await fetch(ctx + 'system/checkedin/' + action, {
                method: 'POST', credentials: 'same-origin', mode: 'same-origin',
                redirect: 'error', headers: headers, body: form, signal: signal
            });
        } catch (error) {
            if (signal.aborted) throw error;
            throw new Error('无法连接考勤服务，请检查网络和登录状态。');
        }
        if (!response.ok || !(response.headers.get('content-type') || '').includes('application/json')) {
            throw new Error('考勤服务暂不可用，请检查登录状态或稍后重试。');
        }
        const result = await response.json();
        if (!result || result.code !== 0 || !result.data) {
            throw new Error((result && typeof result.msg === 'string' && result.msg) || '考勤服务返回错误。');
        }
        return result.data;
    }

    return {camera: camera, capture: capture, submit: submit};
}());
