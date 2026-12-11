import type { ComponentType } from 'react';
import type { KnownComponent, UiComponent } from '../graphql';
import { HeroBanner } from './HeroBanner';
import { RatingLimitSelector } from './RatingLimitSelector';
import { SectionHeader } from './SectionHeader';
import { ShowRow } from './ShowRow';
import { ShowVisibilityList } from './ShowVisibilityList';

/** What every screen component receives: its data, and a way to say "I changed something". */
export interface ComponentProps<T extends KnownComponent> {
  component: T;
  /** Call after a mutation, so the screen is fetched again with the new state. */
  onChange: () => void;
}

/**
 * The registry: __typename -> React component.
 *
 * This mapped type requires an entry for EVERY known component type, so TypeScript
 * fails the build if one is missing. It's the client-side twin of the server's sealed
 * interface + exhaustive switch (ScreenMapper.java).
 */
type Registry = {
  [K in KnownComponent['__typename']]: ComponentType<ComponentProps<Extract<KnownComponent, { __typename: K }>>>;
};

const registry: Registry = {
  HeroBanner,
  ShowRow,
  SectionHeader,
  RatingLimitSelector,
  ShowVisibilityList,
};

function isKnown(component: UiComponent): component is KnownComponent {
  return component.__typename in registry;
}

/**
 * Draw one server-sent component. An unknown __typename (a component type added on
 * the server after this client was built) is skipped instead of crashing the screen,
 * so the server can ship new components without breaking older clients.
 */
export function RenderComponent({ component, onChange }: { component: UiComponent; onChange: () => void }) {
  if (!isKnown(component)) {
    console.warn(`Skipping unknown component type "${component.__typename}" (id ${component.id})`);
    return null;
  }
  // TypeScript can't connect "registry[component.__typename]" to the matching props type
  // on its own; the Registry type above already guarantees they match.
  const Component = registry[component.__typename] as ComponentType<ComponentProps<KnownComponent>>;
  return <Component component={component} onChange={onChange} />;
}
