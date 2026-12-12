import Ionicons from '@expo/vector-icons/Ionicons';
import { router, useFocusEffect } from 'expo-router';
import React, { useCallback, useState } from 'react';
import { Pressable, RefreshControl, ScrollView, StyleSheet, Text, View } from 'react-native';
import { api, PartInfo, Stats } from '../../api';
import { useAuth } from '../../auth';
import { Header } from '../../components/Header';
import { Card, ErrorText, IconName, SectionTitle } from '../../components/ui';
import { colors, LEADER, radius } from '../../theme';

export default function Home() {
  const { user } = useAuth();
  const [stats, setStats] = useState<Stats | null>(null);
  const [parts, setParts] = useState<PartInfo[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [s, p] = await Promise.all([api.stats(), api.parts()]);
      setStats(s);
      setParts(p);
    } catch (e: any) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }, []);

  useFocusEffect(
    useCallback(() => {
      load();
    }, [load]),
  );

  const open = (params: Record<string, string>) => router.push({ pathname: '/search', params });
  const part = parts[0];

  return (
    <View style={{ flex: 1 }}>
      <Header title={LEADER} subtitle={`नमस्कार, ${user?.name ?? ''}`} />
      <ScrollView contentContainerStyle={{ padding: 16 }} refreshControl={<RefreshControl refreshing={loading} onRefresh={load} />}>
        <ErrorText text={error} />
        {part && (
          <Card style={{ backgroundColor: colors.goldLight, borderColor: colors.gold }}>
            <View style={{ flexDirection: 'row', alignItems: 'center' }}>
              <Ionicons name="location" size={18} color={colors.navy} />
              <Text style={st.partTitle}>
                भाग {part.partNo} · {part.village ?? ''}
              </Text>
            </View>
            <Text style={st.partText}>{part.assembly ? `विधानसभा: ${part.assembly}` : ''}</Text>
            {part.pollingStation ? <Text style={st.partText}>मतदान केंद्र: {part.pollingStation}</Text> : null}
          </Card>
        )}

        <View style={st.hero}>
          <View style={{ flex: 1 }}>
            <Text style={st.heroNum}>{stats?.total ?? '—'}</Text>
            <Text style={st.heroLabel}>एकूण मतदार</Text>
          </View>
          <View style={st.heroSplit}>
            <Text style={st.heroSmall}>पुरुष {stats?.male ?? '—'}</Text>
            <Text style={st.heroSmall}>स्त्री {stats?.female ?? '—'}</Text>
            <Text style={st.heroSmall}>कुटुंबे {stats?.families ?? '—'}</Text>
          </View>
        </View>

        <SectionTitle>समर्थनाचा अंदाज</SectionTitle>
        <View style={st.row}>
          <ColorStat label="आपला" n={stats?.green} color={colors.green} onPress={() => open({ color: 'GREEN' })} />
          <ColorStat label="तटस्थ" n={stats?.yellow} color={colors.yellow} onPress={() => open({ color: 'YELLOW' })} />
          <ColorStat label="विरोधी" n={stats?.red} color={colors.red} onPress={() => open({ color: 'RED' })} />
        </View>
        <Pressable onPress={() => open({ color: 'NONE' })}>
          <Text style={st.link}>अजून ठरवलं नाही: {stats?.noColor ?? '—'} →</Text>
        </Pressable>

        <SectionTitle>काम आणि संपर्क</SectionTitle>
        <View style={st.grid}>
          <Tile icon="checkmark-done" label="मतदान झाले" n={stats?.voted} onPress={() => open({ voted: 'true' })} />
          <Tile icon="call" label="मोबाईल आहे" n={stats?.withMobile} onPress={() => open({ hasMobile: 'true' })} />
          <Tile icon="time" label="काम बाकी" n={stats?.pendingWork} onPress={() => open({ workStatus: 'PENDING' })} tint={colors.danger} />
          <Tile icon="checkmark-circle" label="काम पूर्ण" n={stats?.doneWork} onPress={() => open({ workStatus: 'DONE' })} />
          <Tile icon="star" label="महत्त्वाचे" n={stats?.important} onPress={() => open({ important: 'true' })} tint={colors.gold} />
          <Tile icon="people" label="मोबाईल नाही" n={stats ? stats.total - stats.withMobile : undefined} onPress={() => open({ hasMobile: 'false' })} />
        </View>

        <Pressable onPress={() => router.push('/assistant')} style={st.aiCard}>
          <Ionicons name="sparkles" size={26} color={colors.gold} />
          <View style={{ flex: 1, marginLeft: 12 }}>
            <Text style={{ color: '#fff', fontWeight: '800', fontSize: 16 }}>AI सहाय्यकाला विचारा</Text>
            <Text style={{ color: '#C9D6E3', fontSize: 12.5 }}>"दीपक गायकवाड चं कुटुंब दाखव" · "कोणाची कामं बाकी आहेत?"</Text>
          </View>
          <Ionicons name="chevron-forward" size={20} color="#fff" />
        </Pressable>
        {stats && stats.needsReview > 0 && user?.role === 'ADMIN' && (
          <Pressable onPress={() => open({ needsReview: 'true' })}>
            <Text style={[st.link, { color: colors.danger }]}>तपासायच्या नोंदी (OCR अपूर्ण): {stats.needsReview} →</Text>
          </Pressable>
        )}
      </ScrollView>
    </View>
  );
}

function ColorStat({ label, n, color, onPress }: { label: string; n?: number; color: string; onPress: () => void }) {
  return (
    <Pressable onPress={onPress} style={[st.colorStat, { borderTopColor: color }]}>
      <Text style={[st.colorNum, { color }]}>{n ?? '—'}</Text>
      <Text style={st.colorLabel}>{label}</Text>
    </Pressable>
  );
}

function Tile({ icon, label, n, onPress, tint = colors.teal }: { icon: IconName; label: string; n?: number; onPress: () => void; tint?: string }) {
  return (
    <Pressable onPress={onPress} style={st.tile}>
      <Ionicons name={icon} size={20} color={tint} />
      <Text style={st.tileNum}>{n ?? '—'}</Text>
      <Text style={st.tileLabel}>{label}</Text>
    </Pressable>
  );
}

const st = StyleSheet.create({
  partTitle: { fontWeight: '800', color: colors.navy, marginLeft: 6, fontSize: 15 },
  partText: { color: colors.text, fontSize: 12.5, marginTop: 3 },
  hero: { flexDirection: 'row', backgroundColor: colors.teal, borderRadius: radius.lg, padding: 18, marginBottom: 14, alignItems: 'center' },
  heroNum: { color: '#fff', fontSize: 38, fontWeight: '800' },
  heroLabel: { color: '#D7F2EE', fontWeight: '600' },
  heroSplit: { alignItems: 'flex-end', gap: 3 },
  heroSmall: { color: '#fff', fontWeight: '700' },
  row: { flexDirection: 'row', gap: 10 },
  colorStat: { flex: 1, backgroundColor: '#fff', borderRadius: radius.md, padding: 12, borderTopWidth: 5, borderWidth: 1, borderColor: colors.border, alignItems: 'center' },
  colorNum: { fontSize: 24, fontWeight: '800' },
  colorLabel: { color: colors.muted, fontWeight: '700', marginTop: 2 },
  link: { color: colors.teal, fontWeight: '700', marginVertical: 10 },
  grid: { flexDirection: 'row', flexWrap: 'wrap', gap: 10 },
  tile: { width: '31%', flexGrow: 1, backgroundColor: '#fff', borderRadius: radius.md, padding: 12, borderWidth: 1, borderColor: colors.border },
  tileNum: { fontSize: 20, fontWeight: '800', color: colors.text, marginTop: 6 },
  tileLabel: { color: colors.muted, fontSize: 12, fontWeight: '600' },
  aiCard: { flexDirection: 'row', alignItems: 'center', backgroundColor: colors.navy, borderRadius: radius.lg, padding: 16, marginTop: 16, marginBottom: 6 },
});
