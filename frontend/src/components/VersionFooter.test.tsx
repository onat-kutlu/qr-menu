import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import { VersionFooter } from './VersionFooter';

describe('VersionFooter', () => {
  it('renders the build-time package version from the Vite constant', () => {
    expect(__APP_VERSION__).toBe('0.0.1');
    render(<VersionFooter />);
    expect(screen.getByRole('contentinfo')).toHaveTextContent('QR Menu · v0.0.1');
    expect(screen.getByRole('contentinfo')).toHaveAccessibleName('QR Menu frontend version 0.0.1');
  });
});
