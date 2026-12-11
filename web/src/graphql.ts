/**
 * Query documents and the TypeScript types of their results.
 *
 * The types are written to match the server's schema (schema.graphqls,
 * ui.graphqls). A natural next step would be generating them with GraphQL Code
 * Generator, the client-side twin of DGS codegen.
 */

// ------------------------------------------------------------------ domain types

export type MaturityRating = 'TV_Y' | 'TV_Y7' | 'TV_G' | 'TV_PG' | 'TV_14' | 'TV_MA';

export interface Show {
  id: string;
  title: string;
  releaseYear: number;
  genre: string;
  rating: MaturityRating;
  description: string;
}

export interface Profile {
  id: string;
  displayName: string;
  profileType: 'ADULT' | 'CHILD';
  maxRating: MaturityRating | null;
  avatarKey: string;
  pinProtected: boolean;
}

export interface Viewer {
  household: { id: string; name: string; profiles: Profile[] };
  activeProfile: Profile | null;
}

// ------------------------------------------------------------------ UI components
// One type per GraphQL component type, discriminated by __typename.

export interface HeroBannerComponent {
  __typename: 'HeroBanner';
  id: string;
  tagline: string | null;
  show: Show;
}

export interface ShowRowComponent {
  __typename: 'ShowRow';
  id: string;
  title: string;
  shows: Show[];
}

export interface SectionHeaderComponent {
  __typename: 'SectionHeader';
  id: string;
  title: string;
  subtitle: string | null;
}

export interface RatingLimitSelectorComponent {
  __typename: 'RatingLimitSelector';
  id: string;
  profile: Profile;
  options: MaturityRating[];
}

export interface ShowVisibilityListComponent {
  __typename: 'ShowVisibilityList';
  id: string;
  profile: Profile;
  shows: { hidden: boolean; show: Show }[];
}

export type KnownComponent =
  | HeroBannerComponent
  | ShowRowComponent
  | SectionHeaderComponent
  | RatingLimitSelectorComponent
  | ShowVisibilityListComponent;

/** A component type this client doesn't know yet (the server shipped something newer). */
export interface UnknownComponent {
  __typename: string;
  id: string;
}

export type UiComponent = KnownComponent | UnknownComponent;

export interface Screen {
  name: string;
  title: string;
  components: UiComponent[];
}

// ------------------------------------------------------------------ fragments
// A fragment names a reusable set of fields. "... on ShowRow" applies only when the
// component really is a ShowRow, which is how one query handles every component type.

const SHOW_FIELDS = /* GraphQL */ `
  fragment ShowFields on Show { id title releaseYear genre rating description }
`;

const PROFILE_FIELDS = /* GraphQL */ `
  fragment ProfileFields on Profile { id displayName profileType maxRating avatarKey pinProtected }
`;

const COMPONENT_FIELDS = /* GraphQL */ `
  fragment HeroBannerFields on HeroBanner { tagline show { ...ShowFields } }
  fragment ShowRowFields on ShowRow { title shows { ...ShowFields } }
  fragment SectionHeaderFields on SectionHeader { title subtitle }
  fragment RatingLimitSelectorFields on RatingLimitSelector { profile { ...ProfileFields } options }
  fragment ShowVisibilityListFields on ShowVisibilityList {
    profile { ...ProfileFields }
    shows { hidden show { ...ShowFields } }
  }
`;

// ------------------------------------------------------------------ operations

export const VIEWER_QUERY = /* GraphQL */ `
  query Viewer {
    viewer {
      household { id name profiles { ...ProfileFields } }
      activeProfile { ...ProfileFields }
    }
  }
  ${PROFILE_FIELDS}
`;

/** The same query for every viewer; the server decides what comes back. */
export const HOME_SCREEN_QUERY = /* GraphQL */ `
  query HomeScreen {
    screen(name: "home") {
      name
      title
      components {
        __typename
        id
        ...HeroBannerFields
        ...ShowRowFields
        ...SectionHeaderFields
        ...RatingLimitSelectorFields
        ...ShowVisibilityListFields
      }
    }
  }
  ${COMPONENT_FIELDS}
  ${SHOW_FIELDS}
  ${PROFILE_FIELDS}
`;

export const SELECT_PROFILE = /* GraphQL */ `
  mutation SelectProfile($profileId: ID!, $pin: String) {
    selectProfile(profileId: $profileId, pin: $pin) { id }
  }
`;

export const SET_MAX_RATING = /* GraphQL */ `
  mutation SetMaxRating($profileId: ID!, $rating: MaturityRating) {
    setMaxRating(profileId: $profileId, rating: $rating) { id maxRating }
  }
`;

export const HIDE_SHOW = /* GraphQL */ `
  mutation HideShow($profileId: ID!, $showId: ID!) {
    hideShow(profileId: $profileId, showId: $showId) { id }
  }
`;

export const UNHIDE_SHOW = /* GraphQL */ `
  mutation UnhideShow($profileId: ID!, $showId: ID!) {
    unhideShow(profileId: $profileId, showId: $showId) { id }
  }
`;

// ------------------------------------------------------------------ display helpers

/** TV_Y7 -> "TV-Y7" */
export function ratingLabel(rating: MaturityRating): string {
  return rating.replace('_', '-');
}
