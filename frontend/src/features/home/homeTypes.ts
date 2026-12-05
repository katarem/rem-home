// Mirrors `HomeResponse` / `HomeAppResponse` of the REST contract (plan "API REST").
// Image URLs are relative without a leading slash so they resolve against <base href>.

export type HomeApp = {
  readonly id: string;
  readonly name: string;
  readonly url: string;
  readonly description: string;
  readonly openInNewTab: boolean;
  readonly iconUrl: string | null;
};

export type Home = {
  /** Empty when the administrator has not set one: the UI then shows the localized default greeting. */
  readonly welcomeMessage: string;
  readonly wallpaperUrl: string | null;
  readonly apps: readonly HomeApp[];
};
