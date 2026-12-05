// Mirrors `AdminAppResponse` and `AppRequest` of the REST contract (plan "API REST").

export const iconModes = ['AUTO', 'DASHBOARD_ICON', 'URL', 'UPLOAD'] as const;
export type IconMode = (typeof iconModes)[number];

export type AdminAppIcon = {
  readonly mode: IconMode;
  /** dashboard-icons name or image URL; `null` for AUTO and UPLOAD. */
  readonly ref: string | null;
  /** Relative URL of the stored image; `null` while no icon has been fetched or uploaded. */
  readonly imageUrl: string | null;
  /** ISO-8601 instant of the last icon change. */
  readonly updatedAt: string | null;
};

export type AdminApp = {
  readonly id: string;
  readonly name: string;
  readonly url: string;
  readonly description: string;
  readonly requiredGroups: readonly string[];
  readonly sortOrder: number;
  readonly openInNewTab: boolean;
  readonly icon: AdminAppIcon;
};

export type AppRequest = {
  readonly name: string;
  readonly url: string;
  readonly description: string;
  readonly requiredGroups: readonly string[];
  readonly sortOrder: number;
  readonly openInNewTab: boolean;
  readonly iconMode: IconMode;
  readonly iconRef: string | null;
};
