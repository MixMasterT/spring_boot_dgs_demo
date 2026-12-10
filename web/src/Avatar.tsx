/** avatarKey "orange-tiger" -> an orange circle with a tiger. The server stores only the key. */
const COLORS: Record<string, string> = {
  red: '#c94a4a',
  green: '#3d9a5f',
  purple: '#7a5bd1',
  orange: '#d9822b',
  pink: '#cf5c9b',
  blue: '#3b74cf',
  yellow: '#c9a227',
};

const ANIMALS: Record<string, string> = {
  fox: '🦊',
  owl: '🦉',
  cat: '🐱',
  tiger: '🐯',
  bunny: '🐰',
  whale: '🐳',
  bee: '🐝',
};

export function Avatar({ avatarKey, size = 96 }: { avatarKey: string; size?: number }) {
  const [color, animal] = avatarKey.split('-');
  return (
    <span
      className="avatar"
      style={{ background: COLORS[color] ?? '#555', width: size, height: size, fontSize: size * 0.5 }}
      aria-hidden="true"
    >
      {ANIMALS[animal] ?? '🙂'}
    </span>
  );
}
