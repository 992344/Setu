import Ionicons from '@expo/vector-icons/Ionicons';
import React, { useCallback, useEffect, useState } from 'react';
import { Linking, ScrollView, StyleSheet, Text, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { api, User } from '../../api';
import { useAuth } from '../../auth';
import { Header } from '../../components/Header';
import { Button, Card, Chip, ErrorText, Field, SectionTitle } from '../../components/ui';
import { colors } from '../../theme';

export default function Users() {
  const insets = useSafeAreaInsets();
  const { user: me } = useAuth();
  const [users, setUsers] = useState<User[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [form, setForm] = useState({ name: '', mobile: '', role: 'WORKER', allowedParts: '*' });
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    try {
      setUsers(await api.users());
    } catch (e: any) {
      setError(e.message);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  const create = async () => {
    setError(null);
    setBusy(true);
    try {
      await api.createUser(form);
      setForm({ name: '', mobile: '', role: 'WORKER', allowedParts: '*' });
      await load();
    } catch (e: any) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  };

  const change = async (u: User, ch: Record<string, unknown>) => {
    setError(null);
    try {
      await api.updateUser(u.id, ch);
      await load();
    } catch (e: any) {
      setError(e.message);
    }
  };

  const shareCode = (u: User) => {
    const msg = encodeURIComponent(
      `नमस्कार ${u.name},\nसेतू ॲपसाठी तुमचा activation code: ${u.activationCode}\nमोबाईल: ${u.mobile}\nॲप उघडा → "पहिल्यांदा (Activate)" → नंबर, code आणि नवीन PIN टाका.`,
    );
    Linking.openURL(`https://wa.me/91${u.mobile}?text=${msg}`);
  };

  return (
    <View style={{ flex: 1 }}>
      <Header title="कार्यकर्ते / युजर्स" subtitle={`${users.length} युजर्स`} back />
      <ScrollView contentContainerStyle={{ padding: 16, paddingBottom: 16 + insets.bottom }} keyboardShouldPersistTaps="handled">
        <ErrorText text={error} />
        <SectionTitle>नवीन युजर</SectionTitle>
        <Card>
          <Field label="नाव" value={form.name} onChangeText={(t) => setForm({ ...form, name: t })} />
          <Field label="मोबाईल" value={form.mobile} onChangeText={(t) => setForm({ ...form, mobile: t })} keyboardType="phone-pad" maxLength={13} />
          <Field
            label="कोणते भाग पाहू शकतो (* = सर्व, उदा. 187 किंवा 185-190)"
            value={form.allowedParts}
            onChangeText={(t) => setForm({ ...form, allowedParts: t })}
          />
          <View style={{ flexDirection: 'row', marginBottom: 12 }}>
            <Chip label="कार्यकर्ता" active={form.role === 'WORKER'} onPress={() => setForm({ ...form, role: 'WORKER' })} />
            <Chip label="ॲडमिन" active={form.role === 'ADMIN'} onPress={() => setForm({ ...form, role: 'ADMIN' })} />
          </View>
          <Button title="युजर बनवा" icon="person-add" onPress={create} loading={busy} disabled={!form.name || !form.mobile} />
        </Card>

        <SectionTitle>सर्व युजर्स</SectionTitle>
        {users.map((u) => (
          <Card key={u.id}>
            <View style={{ flexDirection: 'row', alignItems: 'center' }}>
              <Ionicons name={u.role === 'ADMIN' ? 'shield-checkmark' : 'person'} size={20} color={colors.navy} />
              <Text style={st.name}>{u.name}</Text>
              <Text style={{ color: u.active ? colors.green : colors.danger, fontWeight: '700' }}>{u.active ? 'सक्रिय' : 'ब्लॉक'}</Text>
            </View>
            <Text style={st.meta}>
              {u.mobile} · {u.role === 'ADMIN' ? 'ॲडमिन' : 'कार्यकर्ता'} · भाग {u.allowedParts === '*' ? 'सर्व' : u.allowedParts}
            </Text>
            <Text style={st.meta}>
              {u.activated ? `शेवटचा वापर: ${u.lastActiveAt ? new Date(u.lastActiveAt).toLocaleString('en-IN', { dateStyle: 'short', timeStyle: 'short' }) : '—'}` : 'अजून ॲप सुरू केलं नाही'}
            </Text>
            {u.activationCode ? (
              <View style={st.codeBox}>
                <Text style={{ color: colors.muted, fontSize: 12 }}>Activation code</Text>
                <Text selectable style={st.code}>{u.activationCode}</Text>
                <Button title="WhatsApp वर पाठवा" kind="whatsapp" icon="logo-whatsapp" onPress={() => shareCode(u)} />
              </View>
            ) : null}
            {u.id !== me?.id && (
              <View style={{ flexDirection: 'row', gap: 8, marginTop: 10 }}>
                <Button title={u.active ? 'ब्लॉक करा' : 'अनब्लॉक'} kind={u.active ? 'danger' : 'secondary'} style={{ flex: 1 }} onPress={() => change(u, { active: !u.active })} />
                <Button title="Reset (नवीन code)" kind="secondary" style={{ flex: 1 }} onPress={() => change(u, { reset: true })} />
              </View>
            )}
          </Card>
        ))}
      </ScrollView>
    </View>
  );
}

const st = StyleSheet.create({
  name: { marginLeft: 8, fontWeight: '800', fontSize: 16, color: colors.text, flex: 1 },
  meta: { color: colors.muted, fontSize: 13, marginTop: 3 },
  codeBox: { backgroundColor: colors.goldLight, borderRadius: 10, padding: 10, marginTop: 10 },
  code: { fontSize: 24, fontWeight: '800', letterSpacing: 3, color: colors.navy, marginBottom: 8 },
});
