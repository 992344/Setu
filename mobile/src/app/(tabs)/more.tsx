import Ionicons from '@expo/vector-icons/Ionicons';
import { router } from 'expo-router';
import React, { useState } from 'react';
import { Pressable, ScrollView, StyleSheet, Text, View } from 'react-native';
import { getDefaultServerUrl, getServerUrl, setServerUrl } from '../../api';
import { useAuth } from '../../auth';
import { Header } from '../../components/Header';
import { Button, Card, Field, IconName, SectionTitle } from '../../components/ui';
import { colors, LEADER } from '../../theme';

export default function More() {
  const { user, logout } = useAuth();
  const [server, setServer] = useState(getServerUrl());
  const [savedMsg, setSavedMsg] = useState('');
  const isAdmin = user?.role === 'ADMIN';

  return (
    <View style={{ flex: 1 }}>
      <Header title="अधिक" subtitle={LEADER} />
      <ScrollView contentContainerStyle={{ padding: 16 }}>
        <Card>
          <View style={{ flexDirection: 'row', alignItems: 'center' }}>
            <View style={st.avatar}>
              <Ionicons name="person" size={26} color="#fff" />
            </View>
            <View style={{ marginLeft: 12, flex: 1 }}>
              <Text style={st.name}>{user?.name}</Text>
              <Text style={st.sub}>
                {user?.mobile} · {isAdmin ? 'ॲडमिन' : 'कार्यकर्ता'}
              </Text>
              <Text style={st.sub}>भाग: {user?.allowedParts === '*' ? 'सर्व' : user?.allowedParts}</Text>
            </View>
          </View>
        </Card>

        {isAdmin && (
          <>
            <SectionTitle>ॲडमिन</SectionTitle>
            <Item icon="cloud-upload" title="मतदार यादी PDF अपलोड" sub="PDF मधून डेटा काढून डेटाबेसमध्ये भरा" onPress={() => router.push('/admin/upload')} />
            <Item icon="people" title="कार्यकर्ते / युजर्स" sub="नवीन युजर, activation code, ब्लॉक, reset" onPress={() => router.push('/admin/users')} />
            <Item icon="time" title="बदलांची नोंद" sub="कोणी काय बदललं" onPress={() => router.push('/admin/audit')} />
          </>
        )}

        <SectionTitle>सेटिंग</SectionTitle>
        <Card>
          <Field label="सर्व्हरचा पत्ता" value={server} onChangeText={setServer} autoCapitalize="none" autoCorrect={false} />
          <View style={{ flexDirection: 'row', gap: 8 }}>
            <Button
              title="सेव्ह"
              kind="secondary"
              style={{ flex: 1 }}
              onPress={async () => {
                await setServerUrl(server);
                setSavedMsg('सेव्ह झाले');
              }}
            />
            <Button
              title="मूळ पत्ता"
              kind="ghost"
              style={{ flex: 1 }}
              onPress={async () => {
                setServer(getDefaultServerUrl());
                await setServerUrl(getDefaultServerUrl());
                setSavedMsg('मूळ पत्ता लावला');
              }}
            />
          </View>
          {savedMsg ? <Text style={{ color: colors.green, marginTop: 6 }}>{savedMsg}</Text> : null}
        </Card>

        <Button title="लॉगआउट" kind="danger" icon="log-out" onPress={logout} />
        <Text style={st.footer}>Setu v0.1 · डेमो प्रोटोटाइप</Text>
      </ScrollView>
    </View>
  );
}

function Item({ icon, title, sub, onPress }: { icon: IconName; title: string; sub: string; onPress: () => void }) {
  return (
    <Pressable onPress={onPress} style={({ pressed }) => [st.item, pressed && { opacity: 0.8 }]}>
      <View style={st.itemIcon}>
        <Ionicons name={icon} size={20} color={colors.teal} />
      </View>
      <View style={{ flex: 1 }}>
        <Text style={{ fontWeight: '700', fontSize: 15, color: colors.text }}>{title}</Text>
        <Text style={{ color: colors.muted, fontSize: 12.5 }}>{sub}</Text>
      </View>
      <Ionicons name="chevron-forward" size={18} color={colors.muted} />
    </Pressable>
  );
}

const st = StyleSheet.create({
  avatar: { width: 50, height: 50, borderRadius: 25, backgroundColor: colors.teal, alignItems: 'center', justifyContent: 'center' },
  name: { fontSize: 17, fontWeight: '800', color: colors.text },
  sub: { color: colors.muted, fontSize: 13 },
  item: { flexDirection: 'row', alignItems: 'center', backgroundColor: '#fff', borderRadius: 12, padding: 12, marginBottom: 8, borderWidth: 1, borderColor: colors.border },
  itemIcon: { width: 38, height: 38, borderRadius: 10, backgroundColor: colors.tealLight, alignItems: 'center', justifyContent: 'center', marginRight: 12 },
  footer: { textAlign: 'center', color: colors.muted, fontSize: 12, marginTop: 16 },
});
