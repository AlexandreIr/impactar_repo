"use client";

import { useEffect, useImperativeHandle, useRef, type Ref } from "react";

// ---------------------------------------------------------------------------
// Tipos mínimos da YouTube IFrame API
// ---------------------------------------------------------------------------
interface YTPlayer {
  getCurrentTime?: () => number;
  seekTo?: (seconds: number, allowSeekAhead: boolean) => void;
  playVideo?: () => void;
  getDuration?: () => number;
  cueVideoById?: (options: { videoId: string; startSeconds?: number }) => void;
  destroy: () => void;
}

interface YTNamespace {
  Player: new (
    element: HTMLElement,
    options: {
      videoId: string;
      host?: string;
      playerVars?: Record<string, number | string>;
      events?: { onReady?: () => void; onStateChange?: (event: { data: number }) => void };
    },
  ) => YTPlayer;
  PlayerState: { ENDED: number; PLAYING: number; PAUSED: number };
}

declare global {
  interface Window {
    YT?: YTNamespace;
    onYouTubeIframeAPIReady?: () => void;
  }
}

let apiPromise: Promise<YTNamespace> | null = null;

/** Carrega o script da IFrame API uma única vez. */
function loadYouTubeApi(): Promise<YTNamespace> {
  if (window.YT?.Player) return Promise.resolve(window.YT);
  if (!apiPromise) {
    apiPromise = new Promise((resolve) => {
      const previous = window.onYouTubeIframeAPIReady;
      window.onYouTubeIframeAPIReady = () => {
        previous?.();
        if (window.YT) resolve(window.YT);
      };
      const script = document.createElement("script");
      script.src = "https://www.youtube.com/iframe_api";
      script.async = true;
      document.head.appendChild(script);
    });
  }
  return apiPromise;
}

const REPORT_INTERVAL_MS = 15_000;
/** Parou a menos disto do fim: conta como assistido e a próxima abertura começa do início. */
const END_MARGIN_SECONDS = 5;
/** Fração do vídeo que conta como aula assistida (S6-05): 90%. */
export const COMPLETION_THRESHOLD = 0.9;
/** Frequência da conferência dos 90% enquanto o vídeo toca. */
const THRESHOLD_CHECK_MS = 2_000;

export interface YouTubePlayerHandle {
  /** Segundo atual (0 enquanto o player carrega). */
  getPosition: () => number;
  /** Vai para o segundo, toca e traz o vídeo para a tela. */
  seekTo: (seconds: number) => void;
}

interface YouTubePlayerProps {
  ref?: Ref<YouTubePlayerHandle>;
  videoId: string;
  /** Título da aula: vira o nome acessível do iframe (S5-03, WCAG 4.1.2). */
  title: string;
  /** Segundo em que o vídeo começa (retomada). */
  startSeconds: number;
  /** Momento escolhido (link de anotação): vale mesmo a poucos segundos do fim. */
  exactStart?: boolean;
  /** Posição atual: a cada 15 s tocando, ao pausar, ao sair da aula ou da aba. No fim do vídeo, 0. */
  onProgress: (seconds: number) => void;
  onEnded?: () => void;
  /** Chamado uma vez por carregamento quando o vídeo passa de 90% (S6-05). */
  onNearlyComplete?: () => void;
}

/**
 * Player do YouTube com retomada e registro de posição. Vídeo assistido até o fim recomeça do início.
 * Use key={lessonId} para recriar o player ao trocar de aula.
 */
export function YouTubePlayer({
  ref,
  videoId,
  title,
  startSeconds,
  exactStart = false,
  onProgress,
  onEnded,
  onNearlyComplete,
}: YouTubePlayerProps) {
  const containerRef = useRef<HTMLDivElement>(null);
  const playerRef = useRef<YTPlayer | null>(null);
  const onProgressRef = useRef(onProgress);
  const onEndedRef = useRef(onEnded);
  const onNearlyCompleteRef = useRef(onNearlyComplete);
  const titleRef = useRef(title);

  useEffect(() => {
    onProgressRef.current = onProgress;
    onEndedRef.current = onEnded;
    onNearlyCompleteRef.current = onNearlyComplete;
    titleRef.current = title;
    containerRef.current?.querySelector("iframe")?.setAttribute("title", `Vídeo da aula: ${title}`);
  });

  useImperativeHandle(
    ref,
    () => ({
      getPosition: () => Math.floor(playerRef.current?.getCurrentTime?.() ?? 0),
      seekTo: (seconds) => {
        playerRef.current?.seekTo?.(seconds, true);
        playerRef.current?.playVideo?.();
        containerRef.current?.scrollIntoView({ behavior: "smooth", block: "center" });
      },
    }),
    [],
  );

  useEffect(() => {
    const container = containerRef.current;
    if (!container) return;

    let player: YTPlayer | null = null;
    let interval: number | undefined;
    let thresholdInterval: number | undefined;
    let thresholdReached = false;
    let cancelled = false;
    let lastReported = -1;
    let ended = false;

    const save = (seconds: number) => {
      if (seconds === lastReported) return;
      lastReported = seconds;
      onProgressRef.current(seconds);
    };
    const report = () => {
      if (ended) return; // já gravou o recomeço
      const seconds = Math.floor(player?.getCurrentTime?.() ?? 0);
      if (seconds > 0) save(seconds);
    };
    // Passou de 90%: avisa uma vez (a página marca a aula como concluída)
    const checkThreshold = () => {
      if (thresholdReached) return;
      const duration = player?.getDuration?.() ?? 0;
      const current = player?.getCurrentTime?.() ?? 0;
      if (duration > 0 && current / duration >= COMPLETION_THRESHOLD) {
        thresholdReached = true;
        window.clearInterval(thresholdInterval);
        onNearlyCompleteRef.current?.();
      }
    };
    // Trocar de aba, bloquear o celular ou fechar a página
    const onVisibilityChange = () => {
      if (document.visibilityState === "hidden") report();
    };
    document.addEventListener("visibilitychange", onVisibilityChange);

    loadYouTubeApi().then((YT) => {
      if (cancelled) return;
      const target = document.createElement("div");
      container.appendChild(target); // a API substitui este elemento pelo iframe

      player = new YT.Player(target, {
        // A API troca o title do iframe ao carregar: o nosso é reaplicado no onReady
        videoId,
        host: "https://www.youtube-nocookie.com",
        playerVars: { start: Math.max(0, Math.floor(startSeconds)), rel: 0, modestbranding: 1, playsinline: 1 },
        events: {
          onReady: () => {
            container.querySelector("iframe")?.setAttribute("title", `Vídeo da aula: ${titleRef.current}`);
            const duration = player?.getDuration?.() ?? 0;
            if (!exactStart && startSeconds > 0 && duration > 0 && startSeconds >= duration - END_MARGIN_SECONDS) {
              player?.cueVideoById?.({ videoId, startSeconds: 0 });
              save(0);
            }
          },
          onStateChange: (event) => {
            window.clearInterval(interval);
            window.clearInterval(thresholdInterval);
            if (event.data === YT.PlayerState.PLAYING) {
              ended = false;
              interval = window.setInterval(report, REPORT_INTERVAL_MS);
              if (!thresholdReached) thresholdInterval = window.setInterval(checkThreshold, THRESHOLD_CHECK_MS);
            } else if (event.data === YT.PlayerState.ENDED) {
              ended = true;
              checkThreshold();
              save(0);
              onEndedRef.current?.();
            } else {
              report();
            }
          },
        },
      });
      playerRef.current = player;
    });

    return () => {
      cancelled = true;
      window.clearInterval(interval);
      window.clearInterval(thresholdInterval);
      document.removeEventListener("visibilitychange", onVisibilityChange);
      report();
      player?.destroy();
      playerRef.current = null;
      container.innerHTML = "";
    };
  }, [videoId, startSeconds, exactStart]);

  return (
    <div
      ref={containerRef}
      // No celular ocupa a largura toda da tela (compensa o px-4 da página)
      className="-mx-4 aspect-video overflow-hidden bg-black md:mx-0 md:rounded-lg [&>iframe]:h-full [&>iframe]:w-full"
    />
  );
}
