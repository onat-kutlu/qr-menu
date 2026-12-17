import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it } from 'vitest';
import { LocaleProvider } from '../lib/i18n';
import { SlugDisplay } from './SlugHelp';

describe('SlugHelp', () => {
  beforeEach(() => localStorage.clear());

  it('exposes an accessible English explanation on focus and tap', async () => {
    const user = userEvent.setup();
    render(<LocaleProvider><SlugDisplay value="cafe-merkez" /></LocaleProvider>);
    const trigger = screen.getByRole('button', { name: 'What is a slug?' });

    await user.hover(trigger);
    expect(trigger).toHaveAttribute('aria-expanded', 'true');
    await user.unhover(trigger);
    expect(trigger).toHaveAttribute('aria-expanded', 'false');

    await user.tab();
    expect(trigger).toHaveFocus();
    expect(trigger).toHaveAttribute('aria-expanded', 'true');
    expect(trigger).toHaveAttribute('aria-describedby');
    expect(screen.getByRole('tooltip')).toHaveTextContent('/qr/menu/cafe-merkez');
    expect(screen.getByRole('tooltip')).toHaveTextContent('old QR codes keep redirecting');

    await user.click(trigger);
    expect(trigger).toHaveAttribute('aria-expanded', 'true');
    await user.click(trigger);
    expect(trigger).toHaveAttribute('aria-expanded', 'false');
  });

  it('provides the same guidance in Turkish', async () => {
    localStorage.setItem('qr-menu-locale', 'tr');
    render(<LocaleProvider><SlugDisplay value="cafe-merkez" /></LocaleProvider>);
    const trigger = screen.getByRole('button', { name: 'Slug nedir?' });
    await userEvent.setup().click(trigger);
    expect(screen.getByRole('tooltip')).toHaveTextContent('Küçük harf, rakam ve tire');
    expect(screen.getByRole('tooltip')).toHaveTextContent('eski QR kodları yeni adrese');
  });
});
