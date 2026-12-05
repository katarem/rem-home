// Mirrors `MeResponse` of the REST contract (plan "API REST").

export type Me = {
  readonly username: string;
  readonly displayName: string;
  readonly email: string | null;
  readonly groups: readonly string[];
  readonly admin: boolean;
  /** Identity provider account page; `null` hides the account button. */
  readonly accountUrl: string | null;
};
