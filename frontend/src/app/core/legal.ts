import { HttpClient } from '@angular/common/http';
import { Injectable, TransferState, inject, makeStateKey } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { isNotFound } from './http';

/** The legal documents an installation publishes. */
export const LEGAL_DOCUMENTS = ['imprint', 'privacy', 'terms'] as const;
export type LegalDocumentName = (typeof LEGAL_DOCUMENTS)[number];

export function isLegalDocument(name: string): name is LegalDocumentName {
  return (LEGAL_DOCUMENTS as readonly string[]).includes(name);
}

/** Key under which the server hands a rendered document to the browser. */
export function legalStateKey(name: LegalDocumentName) {
  return makeStateKey<string | null>('legal-' + name);
}

/**
 * Loads the HTML of a legal document that the operator of the installation provides, or null if
 * there is none. The server reads it from disk (`legal.server.ts`); the browser takes what the
 * server rendered, or asks the server for it.
 */
@Injectable({ providedIn: 'root' })
export class LegalSource {
  private readonly http = inject(HttpClient);
  private readonly state = inject(TransferState);

  async load(name: LegalDocumentName): Promise<string | null> {
    const key = legalStateKey(name);
    if (this.state.hasKey(key)) {
      const html = this.state.get(key, null);
      this.state.remove(key);
      return html;
    }
    try {
      return await firstValueFrom(
        this.http.get('/legal-content/' + name, { responseType: 'text' }),
      );
    } catch (error) {
      if (isNotFound(error)) {
        return null;
      }
      throw error;
    }
  }
}
