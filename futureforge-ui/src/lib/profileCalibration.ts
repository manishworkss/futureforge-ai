export const PROFILE_UPDATED_EVENT = 'ff-profile-updated';

export const UNCALIBRATED_PROFILE_MESSAGE =
  'Your neural profile is currently uncalibrated. Head over to the Profile page to add your education, skills, interests, and career goal (or upload a resume) so I can give you precise, actionable guidance. Let me know what you’d like to focus on once that’s set up!';

export interface ProfileSummary {
  education?: string;
  careerGoal?: string;
  skills?: string[];
  interests?: string[];
  bio?: string;
  semester?: number;
}

export interface ProfileCalibrationStatus {
  hasEducation: boolean;
  hasSkills: boolean;
  hasInterests: boolean;
  hasCareerGoal: boolean;
  isCalibrated: boolean;
  missing: string[];
}

export function getProfileCalibration(profile?: ProfileSummary | null): ProfileCalibrationStatus {
  const hasEducation = Boolean(profile?.education && profile.education.trim().length > 0);
  const hasSkills = Array.isArray(profile?.skills) && profile.skills.some((s) => String(s).trim().length > 0);
  const hasInterests = Array.isArray(profile?.interests) && profile.interests.some((i) => String(i).trim().length > 0);
  const hasCareerGoal = Boolean(profile?.careerGoal && profile.careerGoal.trim().length > 0);

  const missing: string[] = [];
  if (!hasEducation) missing.push('Education');
  if (!hasSkills) missing.push('Skills');
  if (!hasInterests) missing.push('Interests');
  if (!hasCareerGoal) missing.push('Career Goal');

  return {
    hasEducation,
    hasSkills,
    hasInterests,
    hasCareerGoal,
    isCalibrated: hasEducation && hasSkills && hasInterests && hasCareerGoal,
    missing,
  };
}
