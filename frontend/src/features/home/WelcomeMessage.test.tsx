import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';

import { i18n } from '@/i18n';

import { WelcomeMessage } from './WelcomeMessage';

describe('WelcomeMessage', () => {
  it('greets the user with the default message when none is configured', () => {
    render(<WelcomeMessage message="" displayName="Alice" />);

    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('Welcome, Alice!');
  });

  it('uses the Spanish default greeting', async () => {
    await i18n.changeLanguage('es');
    render(<WelcomeMessage message="   " displayName="Alice" />);

    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('¡Hola, Alice!');
  });

  it('replaces every {name} placeholder in the configured message', () => {
    render(<WelcomeMessage message="Hi {name}! Enjoy, {name}." displayName="Bob" />);

    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('Hi Bob! Enjoy, Bob.');
  });

  it('renders the configured message as plain text, never as HTML', () => {
    render(<WelcomeMessage message="<b>Hello</b> {name}" displayName="Bob" />);

    const heading = screen.getByRole('heading', { level: 1 });
    expect(heading).toHaveTextContent('<b>Hello</b> Bob');
    expect(heading.querySelector('b')).toBeNull();
  });
});
