// Mirrors `SettingsResponse` of the REST contract (plan "API REST").

export type Settings = {
  readonly welcomeMessage: string;
  readonly wallpaperUrl: string | null;
};
