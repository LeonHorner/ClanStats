import { RenderMode, ServerRoute } from '@angular/ssr';

export const serverRoutes: ServerRoute[] = [
  {
    // Every page shows current data from the API, so pages are rendered for each request.
    path: '**',
    renderMode: RenderMode.Server,
  },
];
