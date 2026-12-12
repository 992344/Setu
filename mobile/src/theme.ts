export const colors = {
  navy: '#0E2A47',
  navyLight: '#1B3D63',
  teal: '#0F766E',
  tealLight: '#CCEDE9',
  gold: '#C9A227',
  goldLight: '#FBF3D9',
  bg: '#F3F6F9',
  card: '#FFFFFF',
  text: '#13202F',
  muted: '#5B6B7C',
  border: '#DCE3EA',
  danger: '#B42318',
  dangerLight: '#FDECEA',
  green: '#16A34A',
  yellow: '#EAB308',
  red: '#DC2626',
  none: '#B8C2CC',
};

export const radius = { sm: 8, md: 12, lg: 18 };

export const LEADER = 'माननीय श्री जयंत पाटील';

export type DotColor = 'GREEN' | 'YELLOW' | 'RED';

export const dotColor = (c?: string | null) =>
  c === 'GREEN' ? colors.green : c === 'YELLOW' ? colors.yellow : c === 'RED' ? colors.red : colors.none;

export const dotLabel: Record<string, string> = {
  GREEN: 'आपला',
  YELLOW: 'तटस्थ',
  RED: 'विरोधी',
};

export const relationLabel: Record<string, string> = {
  SELF: 'स्वतः',
  FATHER: 'वडील',
  MOTHER: 'आई',
  HUSBAND: 'पती',
  WIFE: 'पत्नी',
  SON: 'मुलगा',
  DAUGHTER: 'मुलगी',
  BROTHER: 'भाऊ',
  SISTER: 'बहीण',
  RELATIVE: 'नातेवाईक',
  FAMILY_MEMBER: 'कुटुंबातील सदस्य',
};

export const printedRelation: Record<string, string> = {
  Father: 'वडील',
  Husband: 'पती',
  Mother: 'आई',
  Wife: 'पत्नी',
  Other: 'इतर',
};

export const genderLabel = (g?: string | null) => (g === 'Male' ? 'पुरुष' : g === 'Female' ? 'स्त्री' : g ?? '');
