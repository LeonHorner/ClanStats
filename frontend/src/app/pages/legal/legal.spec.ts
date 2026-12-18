import { TransferState } from '@angular/core';
import { legalStateKey } from '../../core/legal';
import { PageHarness } from '../../testing/page-harness';

describe('Legal page', () => {
  it('shows the document the operator provides, without scripts', async () => {
    const page = await PageHarness.open('/legal/imprint', '2026-12-25T10:00:00Z');
    page.http
      .expectOne('/legal-content/imprint?language=en')
      .flush('<h2>Operator</h2><p>Example Operator</p><script>alert(1)</script>');
    await page.settle();

    expect(page.text('h1')).toBe('Imprint');
    expect(document.title).toBe('Imprint · ClanStats');
    expect(page.text('article h2')).toBe('Operator');
    expect(page.element.querySelector('article script')).toBeNull();
  });

  it('takes the document rendered on the server', async () => {
    const state = new TransferState();
    state.set(legalStateKey('privacy'), '<p>Server copy</p>');

    const page = await PageHarness.open('/legal/privacy', '2026-12-25T10:00:00Z', [
      { provide: TransferState, useValue: state },
    ]);

    expect(page.text('h1')).toBe('Privacy policy');
    expect(document.title).toBe('Privacy policy · ClanStats');
    expect(page.text('article')).toBe('Server copy');
    page.verify();
  });

  it('says when the operator has not published a document', async () => {
    const page = await PageHarness.open('/legal/terms', '2026-12-25T10:00:00Z');
    await page.fail('/legal-content/terms?language=en', 404);

    expect(page.text('.empty')).toBe(
      'The operator of this installation has not published this page yet.',
    );
  });

  it('knows no other documents', async () => {
    const page = await PageHarness.open('/legal/cookies', '2026-12-25T10:00:00Z');

    expect(page.text('h1')).toBe('Page not found');
    expect(document.title).toBe('Page not found · ClanStats');
    page.verify();
  });
});
