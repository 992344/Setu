import Ionicons from '@expo/vector-icons/Ionicons';
import { useLocalSearchParams } from 'expo-router';
import React, { useCallback, useEffect, useState } from 'react';
import { Alert, Linking, Platform, ScrollView, StyleSheet, Text, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { api, AuditEntry, Family, PartInfo, Voter } from '../../api';
import { Header } from '../../components/Header';
import { Button, Card, ColorPicker, ErrorText, Field, Loading, SectionTitle, Toggle } from '../../components/ui';
import { VoterCard } from '../../components/VoterCard';
import { colors, genderLabel, LEADER, printedRelation } from '../../theme';

const FIELD_LABEL: Record<string, string> = {
  color: 'रंग', voted: 'मतदान', important: 'महत्त्वाचे', mobile: 'मोबाईल', notes: 'नोंद', work: 'काम', workStatus: 'कामाची स्थिती',
};

export default function VoterDetail() {
  const insets = useSafeAreaInsets();
  const { id } = useLocalSearchParams<{ id: string }>();
  const voterId = Number(id);
  const [v, setV] = useState<Voter | null>(null);
  const [family, setFamily] = useState<Family | null>(null);
  const [history, setHistory] = useState<AuditEntry[]>([]);
  const [part, setPart] = useState<PartInfo | null>(null);
  const [form, setForm] = useState({ mobile: '', notes: '', work: '' });
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);
  const [saved, setSaved] = useState(false);

  const load = useCallback(async () => {
    setError(null);
    try {
      const [voter, fam, hist, parts] = await Promise.all([api.voter(voterId), api.family(voterId), api.history(voterId), api.parts()]);
      setV(voter);
      setFamily(fam);
      setHistory(hist);
      setPart(parts.find((p) => p.partNo === voter.partNo) ?? null);
      setForm({ mobile: voter.mobile ?? '', notes: voter.notes ?? '', work: voter.work ?? '' });
    } catch (e: any) {
      setError(e.message);
    }
  }, [voterId]);

  useEffect(() => {
    load();
  }, [load]);

  const patch = async (changes: Record<string, unknown>) => {
    setError(null);
    setSaved(false);
    try {
      const nv = await api.updateVoter(voterId, changes);
      setV(nv);
      setHistory(await api.history(voterId));
      return true;
    } catch (e: any) {
      setError(e.message);
      return false;
    }
  };

  const saveForm = async () => {
    setSaving(true);
    const ok = await patch({ mobile: form.mobile.trim() || null, notes: form.notes.trim() || null, work: form.work.trim() || null });
    setSaving(false);
    if (ok) setSaved(true);
  };

  if (!v) return <View style={{ flex: 1 }}><Header title="मतदार" back />{error ? <ErrorText text={error} /> : <Loading />}</View>;

  const slip =
    `नमस्कार ${v.name ?? ''},\n` +
    `मतदार यादी: भाग ${v.partNo ?? '-'}, अनुक्रमांक ${v.serialNo ?? '-'}\n` +
    (v.epic ? `मतदार ओळखपत्र: ${v.epic}\n` : '') +
    (part?.pollingStation ? `मतदान केंद्र: ${part.pollingStation}\n` : '') +
    `\n— ${LEADER}`;

  const openWhatsApp = async () => {
    const msg = encodeURIComponent(slip);
    const url = v.mobile ? `https://wa.me/91${v.mobile}?text=${msg}` : `https://wa.me/?text=${msg}`;
    try {
      await Linking.openURL(url);
    } catch {
      Alert.alert('WhatsApp उघडता आलं नाही');
    }
  };

  const call = () => v.mobile && Linking.openURL(`tel:${v.mobile}`);

  return (
    <View style={{ flex: 1 }}>
      <Header title={v.name ?? 'मतदार'} subtitle={`भाग ${v.partNo ?? '-'} · अनुक्रमांक ${v.serialNo ?? '-'}`} back />
      <ScrollView contentContainerStyle={{ padding: 16, paddingBottom: 40 + insets.bottom }} keyboardShouldPersistTaps="handled">
        <ErrorText text={error} />

        <Card>
          <Row label="वय / लिंग" value={`${v.age ?? '-'} · ${genderLabel(v.gender)}`} />
          <Row label={printedRelation[v.relationType ?? ''] ?? 'नातेवाईक'} value={v.relativeName ?? '-'} />
          <Row label="घर क्रमांक" value={v.houseNo || '-'} />
          <Row label="विभाग / गल्ली" value={v.section ?? '-'} />
          <Row label="मतदार ओळखपत्र" value={v.epic ?? '-'} />
          {part?.pollingStation ? <Row label="मतदान केंद्र" value={part.pollingStation} /> : null}
          {v.needsReview ? <Text style={{ color: colors.danger, marginTop: 6 }}>⚠ ही नोंद OCR मधून अपूर्ण आली आहे, ॲडमिनने तपासावी.</Text> : null}
        </Card>

        <View style={{ flexDirection: 'row', gap: 10, marginBottom: 12 }}>
          <Button title="WhatsApp स्लिप" icon="logo-whatsapp" kind="whatsapp" onPress={openWhatsApp} style={{ flex: 1 }} />
          <Button title="कॉल" icon="call" kind="secondary" onPress={call} disabled={!v.mobile} style={{ flex: 0.6 }} />
        </View>

        <SectionTitle>समर्थन</SectionTitle>
        <Card>
          <ColorPicker value={v.color} onChange={(c) => patch({ color: c })} />
          <View style={{ marginTop: 8 }}>
            <Toggle label="मतदान झाले" icon="checkmark-done" value={v.voted} onChange={(x) => patch({ voted: x })} />
            <Toggle label="महत्त्वाचे (★)" icon="star" value={v.important} onChange={(x) => patch({ important: x })} />
          </View>
        </Card>

        <SectionTitle>संपर्क आणि काम</SectionTitle>
        <Card>
          <Field label="मोबाईल नंबर" value={form.mobile} onChangeText={(t) => setForm({ ...form, mobile: t })} keyboardType="phone-pad" maxLength={13} />
          <Field label="काम / मागणी" value={form.work} onChangeText={(t) => setForm({ ...form, work: t })} placeholder="उदा. रस्ता दुरुस्ती, पेन्शन अर्ज" />
          {v.work ? (
            <View style={{ marginBottom: 12 }}>
              <Toggle
                label={v.workStatus === 'DONE' ? 'काम पूर्ण झाले' : 'काम बाकी आहे'}
                icon="checkmark-circle"
                value={v.workStatus === 'DONE'}
                onChange={(x) => patch({ workStatus: x ? 'DONE' : 'PENDING' })}
              />
            </View>
          ) : null}
          <Field label="नोंद / अजून हवी असलेली माहिती" value={form.notes} onChangeText={(t) => setForm({ ...form, notes: t })} multiline />
          <Button title="सेव्ह करा" icon="checkmark-circle" onPress={saveForm} loading={saving} />
          {saved ? <Text style={{ color: colors.green, marginTop: 8, fontWeight: '700' }}>✓ सेव्ह झाले</Text> : null}
        </Card>

        <SectionTitle>कुटुंब {family ? `(${family.count})` : ''}</SectionTitle>
        {family?.address ? <Text style={st.addr}><Ionicons name="location" size={13} /> {family.address}</Text> : null}
        {family?.members
          .filter((m) => m.id !== v.id)
          .map((m) => <VoterCard key={m.id} v={m} showRelation />)}
        {family && family.count <= 1 ? <Text style={{ color: colors.muted, marginBottom: 12 }}>या मतदाराचं कुटुंब यादीत सापडलं नाही.</Text> : null}

        <SectionTitle>बदलांचा इतिहास</SectionTitle>
        {history.length === 0 ? (
          <Text style={{ color: colors.muted }}>अजून कोणताही बदल नाही.</Text>
        ) : (
          history.map((h) => (
            <Text key={h.id} style={st.hist}>
              {new Date(h.at).toLocaleString('en-IN', { dateStyle: 'short', timeStyle: 'short' })} · {h.userName} ·{' '}
              {FIELD_LABEL[h.field] ?? h.field}: {h.oldValue ?? '—'} → {h.newValue ?? '—'}
              {h.source === 'CHAT' ? ' (AI)' : ''}
            </Text>
          ))
        )}
        {Platform.OS === 'web' ? <View style={{ height: 20 }} /> : null}
      </ScrollView>
    </View>
  );
}

function Row({ label, value }: { label: string; value: string }) {
  return (
    <View style={st.row}>
      <Text style={st.rowLabel}>{label}</Text>
      <Text style={st.rowValue}>{value}</Text>
    </View>
  );
}

const st = StyleSheet.create({
  row: { flexDirection: 'row', paddingVertical: 6, borderBottomWidth: StyleSheet.hairlineWidth, borderBottomColor: colors.border },
  rowLabel: { width: 120, color: colors.muted, fontSize: 13.5 },
  rowValue: { flex: 1, color: colors.text, fontWeight: '600', fontSize: 14.5 },
  addr: { color: colors.text, marginBottom: 8 },
  hist: { color: colors.muted, fontSize: 12.5, marginBottom: 6 },
});
