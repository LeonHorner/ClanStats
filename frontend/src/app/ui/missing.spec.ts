import { TestBed } from '@angular/core/testing';
import { RESPONSE_INIT } from '@angular/core';
import { provideRouter } from '@angular/router';
import { Missing } from './missing';

describe('Missing', () => {
  async function render(providers: unknown[] = []): Promise<HTMLElement> {
    TestBed.configureTestingModule({ providers: [provideRouter([]), ...providers] });
    const fixture = TestBed.createComponent(Missing);
    fixture.componentRef.setInput('title', 'Clan not found');
    fixture.componentRef.setInput('text', 'Check the tag.');
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  it('answers a server request with status 404', async () => {
    const response: ResponseInit = { status: 200 };

    await render([{ provide: RESPONSE_INIT, useValue: response }]);

    expect(response.status).toBe(404);
  });

  it('names what is missing in the title of the page', async () => {
    await render();

    expect(document.title).toBe('Clan not found · ClanStats');
    expect(document.querySelector('meta[name="description"]')?.getAttribute('content')).toBe(
      'Check the tag.',
    );
  });

  it('explains what is missing and leads back to the start page', async () => {
    const element = await render();

    expect(element.querySelector('h1')?.textContent).toBe('Clan not found');
    expect(element.querySelector('p')?.textContent).toBe('Check the tag.');
    expect(element.querySelector('a')?.getAttribute('href')).toBe('/');
  });
});
