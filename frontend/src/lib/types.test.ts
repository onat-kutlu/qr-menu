import { describe, expect, it } from 'vitest';
import { calculateMenuOpenRate } from './types';

describe('calculateMenuOpenRate', () => {
  it('returns a percentage for converted visits', () => {
    expect(calculateMenuOpenRate(8, 3)).toBe(37.5);
  });

  it('never exceeds one hundred percent', () => {
    expect(calculateMenuOpenRate(2, 7)).toBe(100);
  });

  it('handles empty and invalid landing counts', () => {
    expect(calculateMenuOpenRate(0, 5)).toBe(0);
    expect(calculateMenuOpenRate(Number.NaN, 5)).toBe(0);
  });
});
