import { describe, expect, it, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { Pager, ResourceTable, ResourceToolbar } from './ResourceTable';
import { LocaleProvider } from '../lib/i18n';

describe('ResourceTable primitives', () => {
  it('renders empty state when there are no records', () => {
    render(<LocaleProvider><ResourceTable headers={['Name', 'Status']} empty>Record</ResourceTable></LocaleProvider>);
    expect(screen.getByRole('status', { name: '' })).toHaveTextContent('No records found.');
    expect(screen.getByRole('region', { name: 'Scrollable table' })).toHaveAttribute('tabindex', '0');
  });

  it('moves to the next page when enabled', async () => {
    const user = userEvent.setup();
    const onPage = vi.fn();
    render(<LocaleProvider><Pager page={0} totalPages={3} onPage={onPage} /></LocaleProvider>);
    await user.click(screen.getByRole('button', { name: 'Next page' }));
    expect(onPage).toHaveBeenCalledWith(1);
  });

  it('gives the responsive search control a visible label and constrained width', () => {
    render(<LocaleProvider><ResourceToolbar search="" onSearch={vi.fn()} placeholder="Search company..." /></LocaleProvider>);
    const input = screen.getByLabelText('Search');
    expect(input).toHaveAttribute('placeholder', 'Search company...');
    expect(input).toHaveClass('min-w-0');
    expect(input.parentElement).toHaveClass('w-full');
  });
});
