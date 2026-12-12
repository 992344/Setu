import React from 'react';
import { StyleSheet, Text, TextStyle, View } from 'react-native';
import { colors } from '../theme';

/**
 * Shows the assistant's reply with simple formatting instead of raw markdown symbols:
 * **bold**, *italic*, `code`, headings (#), bullet lines (- or *) and numbered lines (1. / १.).
 */
export function ChatText({ text, style }: { text: string; style?: TextStyle }) {
  const lines = text.replace(/\r/g, '').split('\n');
  const out: React.ReactNode[] = [];
  lines.forEach((raw, i) => {
    const line = raw.trimEnd();
    if (!line.trim()) {
      out.push(<View key={i} style={{ height: 6 }} />);
      return;
    }
    const heading = line.match(/^\s*#{1,6}\s+(.*)$/);
    if (heading) {
      out.push(
        <Text key={i} style={[style, st.heading]}>
          {inline(heading[1], style)}
        </Text>,
      );
      return;
    }
    const bullet = line.match(/^(\s*)[-*•]\s+(.*)$/);
    const numbered = line.match(/^(\s*)([0-9०-९]+[.)])\s+(.*)$/);
    if (bullet || numbered) {
      const indent = ((bullet ?? numbered)![1].length >= 2 ? 1 : 0) * 14;
      const marker = bullet ? '•' : numbered![2];
      const body = bullet ? bullet[2] : numbered![3];
      out.push(
        <View key={i} style={[st.row, { paddingLeft: indent }]}>
          <Text style={[style, st.marker]}>{marker}</Text>
          <Text style={[style, { flex: 1 }]}>{inline(body, style)}</Text>
        </View>,
      );
      return;
    }
    out.push(
      <Text key={i} style={style}>
        {inline(line, style)}
      </Text>,
    );
  });
  return <View>{out}</View>;
}

function inline(s: string, style?: TextStyle): React.ReactNode[] {
  const parts: React.ReactNode[] = [];
  const re = /(\*\*[^*]+\*\*|__[^_]+__|`[^`]+`|\*[^*\s][^*]*\*)/g;
  let last = 0;
  let m: RegExpExecArray | null;
  let k = 0;
  while ((m = re.exec(s))) {
    if (m.index > last) parts.push(s.slice(last, m.index));
    const t = m[0];
    if (t.startsWith('**') || t.startsWith('__')) parts.push(<Text key={k++} style={st.bold}>{t.slice(2, -2)}</Text>);
    else if (t.startsWith('`')) parts.push(<Text key={k++} style={st.code}>{t.slice(1, -1)}</Text>);
    else parts.push(<Text key={k++} style={st.italic}>{t.slice(1, -1)}</Text>);
    last = m.index + t.length;
  }
  if (last < s.length) parts.push(s.slice(last));
  return parts;
}

const st = StyleSheet.create({
  heading: { fontWeight: '800', fontSize: 16, marginTop: 2, marginBottom: 2, color: colors.navy },
  row: { flexDirection: 'row', marginTop: 2 },
  marker: { minWidth: 18, marginRight: 4, fontWeight: '700', color: colors.teal },
  bold: { fontWeight: '700', color: colors.navy },
  italic: { fontStyle: 'italic', color: colors.muted },
  code: { fontWeight: '700', color: colors.teal },
});
