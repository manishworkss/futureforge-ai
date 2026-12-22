import { describe, it, expect } from 'vitest';
import { getProfileCalibration } from './profileCalibration';

describe('getProfileCalibration', () => {
  it('marks empty profile as uncalibrated with all 4 required fields missing', () => {
    const status = getProfileCalibration(null);
    expect(status.isCalibrated).toBe(false);
    expect(status.missing).toEqual(['Education', 'Skills', 'Interests', 'Career Goal']);
  });

  it('marks partially filled profile as uncalibrated', () => {
    const status = getProfileCalibration({
      education: 'BCA',
      skills: ['Java'],
      interests: [],
      careerGoal: '',
    });
    expect(status.isCalibrated).toBe(false);
    expect(status.missing).toEqual(['Interests', 'Career Goal']);
  });

  it('marks profile calibrated when all 4 required sections are present', () => {
    const status = getProfileCalibration({
      education: 'BCA',
      skills: ['Java', 'SQL'],
      interests: ['Backend'],
      careerGoal: 'Java Developer',
    });
    expect(status.isCalibrated).toBe(true);
    expect(status.missing).toEqual([]);
  });
});
