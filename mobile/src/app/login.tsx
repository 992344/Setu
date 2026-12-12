import Ionicons from '@expo/vector-icons/Ionicons';
import { Redirect } from 'expo-router';
import React, { useState } from 'react';
import { KeyboardAvoidingView, Platform, Pressable, ScrollView, StyleSheet, Text, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { getServerUrl, setServerUrl } from '../api';
import { useAuth } from '../auth';
import { Button, Card, ErrorText, Field } from '../components/ui';
import { colors, LEADER } from '../theme';

export default function Login() {
  const { user, activate, login } = useAuth();
  const insets = useSafeAreaInsets();
  const [mode, setMode] = useState<'login' | 'activate'>('activate');
  const [mobile, setMobile] = useState('');
  const [code, setCode] = useState('');
  const [pin, setPin] = useState('');
  const [pin2, setPin2] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [showServer, setShowServer] = useState(false);
  const [server, setServer] = useState(getServerUrl());

  if (user) return <Redirect href="/" />;

  const submit = async () => {
    setError(null);
    if (mobile.replace(/\D/g, '').length < 10) return setError('10 अंकी मोबाईल नंबर टाका');
    if (!/^\d{4,6}$/.test(pin)) return setError('PIN 4 ते 6 अंकी असावा');
    if (mode === 'activate') {
      if (!code.trim()) return setError('ॲडमिनकडून मिळालेला activation code टाका');
      if (pin !== pin2) return setError('दोन्ही PIN सारखे नाहीत');
    }
    setBusy(true);
    try {
      if (showServer) await setServerUrl(server);
      if (mode === 'activate') await activate(mobile, code, pin);
      else await login(mobile, pin);
    } catch (e: any) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  };

  return (
    <KeyboardAvoidingView style={{ flex: 1, backgroundColor: colors.navy }} behavior={Platform.OS === 'ios' ? 'padding' : undefined}>
      <ScrollView contentContainerStyle={{ flexGrow: 1, paddingTop: insets.top + 30, padding: 20 }} keyboardShouldPersistTaps="handled">
        <View style={st.logo}>
          <Ionicons name="checkbox" size={44} color={colors.gold} />
        </View>
        <Text style={st.app}>सेतू · Setu</Text>
        <Text style={st.leader}>{LEADER}</Text>
        <Text style={st.tag}>मतदार संपर्क ॲप</Text>

        <Card style={{ marginTop: 24, padding: 18 }}>
          <View style={st.tabs}>
            {(['activate', 'login'] as const).map((m) => (
              <Pressable key={m} onPress={() => { setMode(m); setError(null); }} style={[st.tab, mode === m && st.tabOn]}>
                <Text style={[st.tabText, mode === m && { color: '#fff' }]}>{m === 'activate' ? 'पहिल्यांदा (Activate)' : 'लॉगिन'}</Text>
              </Pressable>
            ))}
          </View>
          <ErrorText text={error} />
          <Field label="मोबाईल नंबर" value={mobile} onChangeText={setMobile} keyboardType="phone-pad" maxLength={13} placeholder="98XXXXXXXX" />
          {mode === 'activate' && (
            <Field label="Activation code (ॲडमिनकडून)" value={code} onChangeText={setCode} autoCapitalize="characters" placeholder="उदा. AB12CD34" />
          )}
          <Field label={mode === 'activate' ? 'नवीन PIN ठेवा (4-6 अंक)' : 'PIN'} value={pin} onChangeText={setPin} keyboardType="number-pad" secureTextEntry maxLength={6} />
          {mode === 'activate' && <Field label="PIN पुन्हा टाका" value={pin2} onChangeText={setPin2} keyboardType="number-pad" secureTextEntry maxLength={6} />}
          <Button title={mode === 'activate' ? 'ॲप सुरू करा' : 'लॉगिन करा'} onPress={submit} loading={busy} icon="log-in" />
          <Text style={st.hint}>
            {mode === 'activate'
              ? 'हे फक्त एकदाच करायचं आहे. तुमचं अकाउंट या फोनशी जोडलं जाईल.'
              : 'PIN विसरलात किंवा फोन बदलला? ॲडमिनला "Reset" करायला सांगा.'}
          </Text>
        </Card>

        <Pressable onPress={() => setShowServer(!showServer)} style={{ alignSelf: 'center', padding: 8 }}>
          <Text style={{ color: '#9FB3C8', fontSize: 12 }}>सर्व्हर सेटिंग</Text>
        </Pressable>
        {showServer && (
          <Card>
            <Field label="सर्व्हरचा पत्ता" value={server} onChangeText={setServer} autoCapitalize="none" autoCorrect={false} />
          </Card>
        )}
      </ScrollView>
    </KeyboardAvoidingView>
  );
}

const st = StyleSheet.create({
  logo: { width: 76, height: 76, borderRadius: 20, backgroundColor: colors.navyLight, alignSelf: 'center', alignItems: 'center', justifyContent: 'center' },
  app: { color: '#fff', fontSize: 26, fontWeight: '800', textAlign: 'center', marginTop: 12 },
  leader: { color: colors.gold, fontSize: 18, fontWeight: '700', textAlign: 'center', marginTop: 4 },
  tag: { color: '#C9D6E3', textAlign: 'center', marginTop: 2 },
  tabs: { flexDirection: 'row', backgroundColor: colors.bg, borderRadius: 10, padding: 4, marginBottom: 14 },
  tab: { flex: 1, paddingVertical: 9, borderRadius: 8, alignItems: 'center' },
  tabOn: { backgroundColor: colors.navy },
  tabText: { fontWeight: '700', color: colors.text, fontSize: 13 },
  hint: { color: colors.muted, fontSize: 12, marginTop: 10, textAlign: 'center' },
});
