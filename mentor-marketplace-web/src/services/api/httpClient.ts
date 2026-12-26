import axios, {
  AxiosError,
  type AxiosInstance,
  type InternalAxiosRequestConfig,
} from "axios";
import { apiBaseUrl } from "@/config/env";
import { getStoredAccessToken, getStoredRefreshToken } from "@/lib/sessionUser";
import { refreshSession } from "@/lib/sessionRefresh";
import {
  isAccessTokenExpired,
  redirectToSignInForExpiredSession,
} from "@/lib/sessionExpiry";

type RetriableConfig = InternalAxiosRequestConfig & { retriedAfterRefresh?: boolean };

function createHttpClient(): AxiosInstance {
  const client = axios.create({
    baseURL: apiBaseUrl || undefined,
    timeout: 30_000,
  });

  client.interceptors.request.use(async (config: InternalAxiosRequestConfig) => {
    let token = getStoredAccessToken();
    if (token) {
      if (isAccessTokenExpired(token)) {
        const outcome = await refreshSession();
        token = getStoredAccessToken();
        if (outcome !== "refreshed" || !token) {
          if (outcome === "rejected") {
            redirectToSignInForExpiredSession();
          }
          throw new AxiosError("Session expired", "ERR_SESSION_EXPIRED", config);
        }
      }
      config.headers.set("Authorization", `Bearer ${token}`);
    }

    const method = (config.method ?? "get").toLowerCase();
    const hasBody =
      config.data !== undefined && config.data !== null && config.data !== "";

    // Only set JSON Content-Type when there is a body. A bodyless DELETE with
    // Content-Type: application/json can break CORS preflight so the browser
    // omits Authorization — which surfaces as "Authentication required".
    if (hasBody && (method === "post" || method === "put" || method === "patch")) {
      // Let the browser set multipart boundary for FormData uploads.
      if (config.data instanceof FormData) {
        config.headers.delete("Content-Type");
      } else if (!config.headers.get("Content-Type")) {
        config.headers.set("Content-Type", "application/json");
      }
    } else {
      config.headers.delete("Content-Type");
    }

    return config;
  });

  client.interceptors.response.use(
    (response) => response,
    async (error: AxiosError) => {
      const status = error.response?.status;
      // Only treat 401 as session expiry when we actually sent a token.
      if (status === 401 && getStoredAccessToken()) {
        const config = error.config as RetriableConfig | undefined;
        // The device clock can be wrong, so the server may see the expiry before we do.
        if (
          config &&
          !config.retriedAfterRefresh &&
          !config.url?.startsWith("/auth/") &&
          getStoredRefreshToken()
        ) {
          const outcome = await refreshSession();
          if (outcome === "refreshed") {
            config.retriedAfterRefresh = true;
            return client.request(config);
          }
          if (outcome === "unavailable") {
            return Promise.reject(error);
          }
        }
        redirectToSignInForExpiredSession();
      }
      return Promise.reject(error);
    }
  );

  return client;
}

export const httpClient = createHttpClient();
