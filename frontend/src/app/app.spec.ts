import { fmtNum, fmtMoney } from './core/format';

describe('format', () => {
  it('formate les nombres en français', () => {
    expect(fmtNum(null)).toBe('—');
    expect(fmtMoney(1000)).toContain('DT');
  });
});
