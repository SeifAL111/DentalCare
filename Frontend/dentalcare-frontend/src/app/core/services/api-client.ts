import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { API_GATEWAY_URL } from './api-config';

export type QueryParams = Record<string, string | number | boolean | null | undefined>;

/**
 * Thin HTTP helper targeting the API Gateway.
 * Feature services should call this instead of hardcoding microservice ports.
 */
@Injectable({ providedIn: 'root' })
export class ApiClient {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = inject(API_GATEWAY_URL);

  get<T>(path: string, params?: QueryParams) {
    return this.http.get<T>(`${this.baseUrl}${path}`, { params: toHttpParams(params) });
  }

  post<T>(path: string, body: unknown, params?: QueryParams) {
    return this.http.post<T>(`${this.baseUrl}${path}`, body, { params: toHttpParams(params) });
  }

  patch<T>(path: string, body: unknown = null, params?: QueryParams) {
    return this.http.patch<T>(`${this.baseUrl}${path}`, body, { params: toHttpParams(params) });
  }

  put<T>(path: string, body: unknown) {
    return this.http.put<T>(`${this.baseUrl}${path}`, body);
  }

  delete<T>(path: string) {
    return this.http.delete<T>(`${this.baseUrl}${path}`);
  }
}

/** Drops empty values so that optional filters never reach the services as `?praticien=`. */
function toHttpParams(params: QueryParams = {}): HttpParams {
  let result = new HttpParams();
  for (const [key, value] of Object.entries(params)) {
    if (value !== null && value !== undefined && value !== '') {
      result = result.set(key, value);
    }
  }
  return result;
}
