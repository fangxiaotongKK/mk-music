/// <reference types="vite/client" />
import type { mkApi } from '../electron/preload';

declare global {
  interface Window {
    mkApi: typeof mkApi;
  }
}

export {};
