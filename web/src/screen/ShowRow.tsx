import type { ShowRowComponent } from '../graphql';
import type { ComponentProps } from './registry';
import { ShowTile } from './ShowTile';

export function ShowRow({ component }: ComponentProps<ShowRowComponent>) {
  return (
    <section className="row">
      <h2>{component.title}</h2>
      <div className="row-scroller">
        {component.shows.map((show) => (
          <ShowTile key={show.id} show={show} />
        ))}
      </div>
    </section>
  );
}
