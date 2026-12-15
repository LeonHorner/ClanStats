import { Injectable, TransferState, inject } from '@angular/core';
import { readFile } from 'node:fs/promises';
import { join } from 'node:path';
import { LegalDocumentName, LegalSource, legalStateKey } from './legal';

/**
 * Reads legal documents from `CLANSTATS_LEGAL_DIR` (`imprint.html`, `privacy.html`, `terms.html`)
 * while rendering on the server, and hands them to the browser with the page.
 */
@Injectable()
export class FileLegalSource extends LegalSource {
  private readonly transfer = inject(TransferState);

  override async load(name: LegalDocumentName): Promise<string | null> {
    const html = await readLegalDocument(name);
    this.transfer.set(legalStateKey(name), html);
    return html;
  }
}

/** The HTML of a legal document from the configured directory, or null if there is none. */
export async function readLegalDocument(name: LegalDocumentName): Promise<string | null> {
  const directory = process.env['CLANSTATS_LEGAL_DIR'];
  if (!directory) {
    return null;
  }
  try {
    return await readFile(join(directory, name + '.html'), 'utf8');
  } catch (error) {
    if ((error as NodeJS.ErrnoException).code === 'ENOENT') {
      return null;
    }
    throw error;
  }
}
