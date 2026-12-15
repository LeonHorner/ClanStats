import { RenderMode, ServerRoute } from '@angular/ssr';

export const serverRoutes: ServerRoute[] = [
  {
    path: '',
    renderMode: RenderMode.Prerender,
  },
  {
    // Clan and player pages show current data, so they are rendered for each request.
    path: '**',
    renderMode: RenderMode.Server,
  },
];
