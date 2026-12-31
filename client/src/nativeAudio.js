import { Capacitor, registerPlugin } from '@capacitor/core';

const RelaxifyAudio = registerPlugin('RelaxifyAudio');

export const isNativeAndroid = () =>
  Capacitor.isNativePlatform() && Capacitor.getPlatform() === 'android';

export const resolveStreamUrl = async (videoId, apiBase = '', { forceRefresh = false, useProxyFallback = false } = {}) => {
  if (isNativeAndroid() && !useProxyFallback) {
    const res = await RelaxifyAudio.getStreamUrl({ videoId, forceRefresh });
    return res.url;
  }
  return `${apiBase}/api/stream?url=${encodeURIComponent(`https://www.youtube.com/watch?v=${videoId}`)}`;
};

export const prewarmStreams = (videoIds = []) => {
  if (!isNativeAndroid()) return;
  videoIds
    .filter(Boolean)
    .slice(0, 2)
    .forEach((videoId) => {
      RelaxifyAudio.prewarmStream({ videoId }).catch(() => {});
    });
};

export const triggerTrackDownload = async (item, apiBase = '') => {
  if (isNativeAndroid()) {
    return RelaxifyAudio.downloadAudio({
      videoId: item.videoId,
      title: item.title || 'relaxify-track',
    });
  }
  const url = `${apiBase}/api/stream/download?url=${encodeURIComponent(`https://www.youtube.com/watch?v=${item.videoId}`)}&title=${encodeURIComponent(item.title || 'relaxify-track')}`;
  const a = document.createElement('a');
  a.href = url;
  a.download = `${item.title || 'relaxify-track'}.mp3`;
  document.body.appendChild(a);
  a.click();
  a.remove();
};

export const updateNativeMediaState = (state) => {
  if (!isNativeAndroid()) return;
  RelaxifyAudio.updateMediaState(state).catch(() => {});
};

export const updateNativeGlassUi = (state) => {
  if (!isNativeAndroid()) return;
  RelaxifyAudio.updateGlassUi(state).catch(() => {});
};

export const refreshNativeGlassBackdrop = () => {
  if (!isNativeAndroid()) return;
  RelaxifyAudio.refreshGlassBackdrop().catch(() => {});
};

export const stopNativeMediaService = () => {
  if (!isNativeAndroid()) return;
  RelaxifyAudio.stopMediaService().catch(() => {});
};

export const onNativeMediaAction = (handler) => {
  if (!isNativeAndroid()) return () => {};
  const listenerPromise = RelaxifyAudio.addListener('mediaAction', handler);
  return () => {
    listenerPromise.then((handle) => handle?.remove?.()).catch(() => {});
  };
};
