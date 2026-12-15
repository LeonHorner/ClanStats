import { HttpInterceptorFn } from '@angular/common/http';
import { InjectionToken, inject } from '@angular/core';

/**
 * Origin of the ClanStats HTTP API. In the browser this is the page's own origin (the router of an
 * installation sends `/api` to the backend); during server rendering it is the backend's internal
 * address from `CLANSTATS_API_URL`.
 */
export const API_BASE_URL = new InjectionToken<string>('API_BASE_URL');

/** Sends requests for `/api/...` to the API origin. */
export const apiBaseInterceptor: HttpInterceptorFn = (request, next) =>
  request.url.startsWith('/api/')
    ? next(request.clone({ url: inject(API_BASE_URL) + request.url }))
    : next(request);
