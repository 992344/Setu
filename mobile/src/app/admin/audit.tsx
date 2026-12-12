import { router } from 'expo-router';
import React, { useEffect, useState } from 'react';
import { FlatList, Pressable, Text, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { api, AuditEntry } from '../../api';
import { Header } from '../../components/Header';
import { Empty, ErrorText } from '../../components/ui';
import { colors } from '../../theme';

const FIELD: Record<string, string> = {
  color: 'रंग', voted: 'मतदान', important: 'महत्त्वाचे', mobile: 'मोबाईल', notes: 'नोंद', work: 'काम', workStatus: 'कामाची स्थिती',
};

export default function Audit() {
  const insets = useSafeAreaInsets();
  const [rows, setRows] = useState<AuditEntry[]>([]);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    api.audit().then(setRows).catch((e) => setError(e.message));
  }, []);

  return (
    <View style={{ flex: 1 }}>
      <Header title="बदलांची नोंद" subtitle="शेवटचे 100 बदल" back />
      <ErrorText text={error} />
      <FlatList
        data={rows}
        keyExtractor={(r) => String(r.id)}
        contentContainerStyle={{ padding: 16, paddingBottom: 16 + insets.bottom }}
        ListEmptyComponent={<Empty text="अजून कोणताही बदल नाही" icon="time" />}
        renderItem={({ item }) => (
          <Pressable
            onPress={() => router.push({ pathname: '/voter/[id]', params: { id: String(item.voterId) } })}
            style={{ backgroundColor: '#fff', borderRadius: 10, padding: 12, marginBottom: 8, borderWidth: 1, borderColor: colors.border }}
          >
            <Text style={{ fontWeight: '700', color: colors.text }}>
              {item.userName} · {FIELD[item.field] ?? item.field} {item.source === 'CHAT' ? '(AI)' : ''}
            </Text>
            <Text style={{ color: colors.muted, marginTop: 2 }}>
              मतदार #{item.voterId}: {item.oldValue ?? '—'} → {item.newValue ?? '—'}
            </Text>
            <Text style={{ color: colors.muted, fontSize: 12, marginTop: 2 }}>
              {new Date(item.at).toLocaleString('en-IN', { dateStyle: 'short', timeStyle: 'short' })}
            </Text>
          </Pressable>
        )}
      />
    </View>
  );
}
