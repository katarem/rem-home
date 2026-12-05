import { useState } from 'react';

import { cn } from '@/lib/cn';

const FALLBACK_BACKGROUNDS = [
  'bg-sky-600',
  'bg-emerald-600',
  'bg-violet-600',
  'bg-amber-600',
  'bg-rose-600',
  'bg-teal-600',
  'bg-indigo-600',
  'bg-fuchsia-600',
] as const;

const SIZE_CLASSES = {
  md: 'size-12 rounded-xl text-xl',
  lg: 'size-16 rounded-2xl text-2xl',
} as const;

const SIZE_PIXELS = { md: 48, lg: 64 } as const;

type AppIconProps = {
  /** App name: its first letter is shown when there is no icon or the icon cannot be loaded. */
  name: string;
  /** Icon URL (relative to the document base URL) or `null` when the app has no icon yet. */
  src: string | null;
  size?: keyof typeof SIZE_CLASSES;
  className?: string;
};

function initialOf(name: string): string {
  const [first] = Array.from(name.trim());
  return first === undefined ? '?' : first.toLocaleUpperCase();
}

/** Same name, same colour: keeps the fallback stable between visits. */
function fallbackBackground(name: string): string {
  let hash = 0;
  for (const char of name) {
    hash = (hash * 31 + (char.codePointAt(0) ?? 0)) % 1_000_003;
  }
  return FALLBACK_BACKGROUNDS[hash % FALLBACK_BACKGROUNDS.length] ?? 'bg-sky-600';
}

/**
 * Decorative app icon. The app name is always rendered next to it, so the image has an empty `alt`
 * and the letter fallback is hidden from assistive technologies.
 */
export function AppIcon({ name, src, size = 'md', className }: AppIconProps) {
  const [failedSrc, setFailedSrc] = useState<string | null>(null);
  const sizeClasses = SIZE_CLASSES[size];

  if (src !== null && src !== failedSrc) {
    return (
      <img
        src={src}
        alt=""
        width={SIZE_PIXELS[size]}
        height={SIZE_PIXELS[size]}
        loading="lazy"
        decoding="async"
        onError={() => {
          setFailedSrc(src);
        }}
        className={cn('shrink-0 object-contain', sizeClasses, className)}
      />
    );
  }

  return (
    <span
      aria-hidden="true"
      className={cn(
        'flex shrink-0 items-center justify-center font-semibold text-white select-none',
        sizeClasses,
        fallbackBackground(name),
        className,
      )}
    >
      {initialOf(name)}
    </span>
  );
}
