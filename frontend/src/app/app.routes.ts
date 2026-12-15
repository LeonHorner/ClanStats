import { Routes } from '@angular/router';

const clanGames = () => import('./pages/clan-games/clan-games').then((m) => m.ClanGames);
const wars = () => import('./pages/wars/wars').then((m) => m.Wars);
const warLeague = () => import('./pages/war-league/war-league').then((m) => m.WarLeague);
const raidWeekends = () =>
  import('./pages/raid-weekends/raid-weekends').then((m) => m.RaidWeekends);

export const routes: Routes = [
  {
    path: '',
    loadComponent: () => import('./pages/home/home').then((m) => m.Home),
    title: 'ClanStats',
  },
  {
    path: 'clans/:clanTag',
    loadComponent: () => import('./pages/clan/clan-layout').then((m) => m.ClanLayout),
    children: [
      {
        path: 'clan-games',
        loadComponent: clanGames,
        title: $localize`:@@clanGames.documentTitle:Clan Games · ClanStats`,
      },
      {
        path: 'clan-games/:season',
        loadComponent: clanGames,
        title: $localize`:@@clanGames.documentTitle:Clan Games · ClanStats`,
      },
      {
        path: 'wars',
        loadComponent: wars,
        title: $localize`:@@war.documentTitle:Clan war · ClanStats`,
      },
      {
        path: 'wars/:war',
        loadComponent: wars,
        title: $localize`:@@war.documentTitle:Clan war · ClanStats`,
      },
      {
        path: 'war-league',
        loadComponent: warLeague,
        title: $localize`:@@league.documentTitle:Clan War League · ClanStats`,
      },
      {
        path: 'war-league/:season',
        loadComponent: warLeague,
        title: $localize`:@@league.documentTitle:Clan War League · ClanStats`,
      },
      {
        path: 'raid-weekends',
        loadComponent: raidWeekends,
        title: $localize`:@@raids.documentTitle:Raid Weekends · ClanStats`,
      },
      {
        path: 'raid-weekends/:weekend',
        loadComponent: raidWeekends,
        title: $localize`:@@raids.documentTitle:Raid Weekends · ClanStats`,
      },
    ],
  },
  {
    path: '**',
    loadComponent: () => import('./pages/not-found/not-found').then((m) => m.NotFound),
    title: $localize`:@@notFound.documentTitle:Page not found · ClanStats`,
  },
];
