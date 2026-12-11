import { ratingLabel, type HeroBannerComponent } from '../graphql';
import type { ComponentProps } from './registry';
import { gradientFor } from './ShowTile';

export function HeroBanner({ component }: ComponentProps<HeroBannerComponent>) {
  const { show, tagline } = component;
  return (
    <section className="hero" style={{ background: gradientFor(show.title) }}>
      {tagline && <p className="hero-tagline">{tagline}</p>}
      <h2>{show.title}</h2>
      <p className="hero-meta">
        <span className="badge">{ratingLabel(show.rating)}</span> {show.releaseYear} · {show.genre}
      </p>
      <p className="hero-description">{show.description}</p>
    </section>
  );
}
