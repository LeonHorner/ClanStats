import { Injectable, TransferState, inject } from '@angular/core';
import { readFile } from 'node:fs/promises';
import { join } from 'node:path';
import { LegalSource, legalStateKey } from './legal';
import { LegalDocumentName, legalFileNames } from './legal-documents';

/**
 * Reads legal documents from `CLANSTATS_LEGAL_DIR` while rendering on the server, and hands them to
 * the browser with the page. A document in the page's language (`privacy.de.html`) is preferred to
 * one for all languages (`privacy.html`).
 */
@Injectable()
export class FileLegalSource extends LegalSource {
  private readonly transfer = inject(TransferState);

  override async load(name: LegalDocumentName): Promise<string | null> {
    const html = await readLegalDocument(name, this.language);
    this.transfer.set(legalStateKey(name), html);
    return html;
  }
}

/** The HTML of a legal document from the configured directory, or null if there is none. */
export async function readLegalDocument(
  name: LegalDocumentName,
  language: string | null,
): Promise<string | null> {
  const directory = process.env['CLANSTATS_LEGAL_DIR'];
  if (!directory) {
    return null;
  }
  for (const file of legalFileNames(name, language)) {
    const html = await readIfPresent(join(directory, file));
    if (html !== null) {
      return html;
    }
  }
  return null;
}

async function readIfPresent(path: string): Promise<string | null> {
  try {
    return await readFile(path, 'utf8');
  } catch (error) {
    if ((error as NodeJS.ErrnoException).code === 'ENOENT') {
      return null;
    }
    throw error;
  }
}
