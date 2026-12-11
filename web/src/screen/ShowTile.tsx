import { ratingLabel, type Show } from '../graphql';

/** A stable color per title: no images are stored, so the client paints a gradient. */
export function gradientFor(text: string): string {
  let hue = 0;
  for (const ch of text) hue = (hue * 31 + (ch.codePointAt(0) ?? 0)) % 360;
  return `linear-gradient(135deg, hsl(${hue} 55% 38%), hsl(${(hue + 60) % 360} 65% 18%))`;
}

export function ShowTile({ show }: { show: Show }) {
  return (
    <article className="tile" style={{ background: gradientFor(show.title) }} title={show.description}>
      <span className="badge">{ratingLabel(show.rating)}</span>
      <h3>{show.title}</h3>
      <p>{show.releaseYear}</p>
    </article>
  );
}
