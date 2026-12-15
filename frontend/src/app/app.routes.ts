import { Routes } from '@angular/router';

const clanGames = () => import('./pages/clan-games/clan-games').then((m) => m.ClanGames);
const wars = () => import('./pages/wars/wars').then((m) => m.Wars);
const warLeague = () => import('./pages/war-league/war-league').then((m) => m.WarLeague);
const donations = () => import('./pages/donations/donations').then((m) => m.Donations);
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
        path: '',
        loadComponent: () => import('./pages/overview/overview').then((m) => m.Overview),
        title: $localize`:@@overview.documentTitle:Clan overview · ClanStats`,
      },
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
      {
        path: 'donations',
        loadComponent: donations,
        title: $localize`:@@donations.documentTitle:Donations · ClanStats`,
      },
      {
        path: 'donations/:season',
        loadComponent: donations,
        title: $localize`:@@donations.documentTitle:Donations · ClanStats`,
      },
      {
        path: 'members',
        loadComponent: () => import('./pages/members/members').then((m) => m.Members),
        title: $localize`:@@members.documentTitle:Members · ClanStats`,
      },
    ],
  },
  {
    path: 'players/:playerTag',
    loadComponent: () => import('./pages/player/player').then((m) => m.Player),
    title: $localize`:@@player.documentTitle:Player · ClanStats`,
  },
  {
    path: 'families/:familyId',
    loadComponent: () => import('./pages/family/family').then((m) => m.Family),
    title: $localize`:@@family.documentTitle:Clan family · ClanStats`,
  },
  {
    path: 'legal/:document',
    loadComponent: () => import('./pages/legal/legal').then((m) => m.Legal),
    title: $localize`:@@legal.documentTitle:Legal · ClanStats`,
  },
  {
    path: '**',
    loadComponent: () => import('./pages/not-found/not-found').then((m) => m.NotFound),
    title: $localize`:@@notFound.documentTitle:Page not found · ClanStats`,
  },
];
