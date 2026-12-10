import type { SectionHeaderComponent } from '../graphql';
import type { ComponentProps } from './registry';

export function SectionHeader({ component }: ComponentProps<SectionHeaderComponent>) {
  return (
    <header className="section-header">
      <h2>{component.title}</h2>
      {component.subtitle && <p>{component.subtitle}</p>}
    </header>
  );
}
