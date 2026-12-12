import Ionicons from '@expo/vector-icons/Ionicons';
import * as DocumentPicker from 'expo-document-picker';
import { router } from 'expo-router';
import React, { useCallback, useEffect, useRef, useState } from 'react';
import { Platform, ScrollView, StyleSheet, Text, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { api, PdfImport } from '../../api';
import { Header } from '../../components/Header';
import { Button, Card, ErrorText, SectionTitle } from '../../components/ui';
import { colors } from '../../theme';

const STATUS: Record<string, string> = { PROCESSING: 'वाचत आहे…', DONE: 'पूर्ण', FAILED: 'अयशस्वी' };

export default function Upload() {
  const insets = useSafeAreaInsets();
  const [imports, setImports] = useState<PdfImport[]>([]);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const poll = useRef<ReturnType<typeof setInterval> | null>(null);

  const load = useCallback(async () => {
    try {
      setImports(await api.imports());
    } catch (e: any) {
      setError(e.message);
    }
  }, []);

  useEffect(() => {
    load();
    poll.current = setInterval(load, 5000);
    return () => {
      if (poll.current) clearInterval(poll.current);
    };
  }, [load]);

  const pick = async () => {
    setError(null);
    const res = await DocumentPicker.getDocumentAsync({ type: 'application/pdf', copyToCacheDirectory: true });
    if (res.canceled || !res.assets?.length) return;
    const a = res.assets[0];
    const form = new FormData();
    if (Platform.OS === 'web' && a.file) form.append('file', a.file, a.name);
    else form.append('file', { uri: a.uri, name: a.name || 'roll.pdf', type: a.mimeType || 'application/pdf' } as any);
    setBusy(true);
    try {
      await api.uploadPdf(form);
      await load();
    } catch (e: any) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  };

  return (
    <View style={{ flex: 1 }}>
      <Header title="मतदार यादी अपलोड" subtitle="PDF → डेटाबेस" back />
      <ScrollView contentContainerStyle={{ padding: 16, paddingBottom: 16 + insets.bottom }}>
        <Card style={{ backgroundColor: colors.goldLight, borderColor: colors.gold }}>
          <Text style={{ color: colors.text, lineHeight: 20 }}>
            निवडणूक आयोगाची मतदार यादी PDF (इंग्रजी) निवडा. सर्व्हर प्रत्येक पानातील मतदारांच्या चौकटी वाचतो (OCR), कुटुंबं जोडतो आणि डेटाबेसमध्ये
            भरतो. 30 पानांना सुमारे 2–4 मिनिटं लागतात. आधीच्या मतदारांची रंग, मोबाईल, कामं ही माहिती तशीच राहते.
          </Text>
        </Card>
        <ErrorText text={error} />
        <Button title="PDF निवडा आणि अपलोड करा" icon="cloud-upload" onPress={pick} loading={busy} />

        <SectionTitle>आधीचे अपलोड</SectionTitle>
        {imports.length === 0 ? <Text style={{ color: colors.muted }}>अजून काही नाही.</Text> : null}
        {imports.map((i) => (
          <Card key={i.id}>
            <View style={{ flexDirection: 'row', alignItems: 'center' }}>
              <Ionicons
                name={i.status === 'DONE' ? 'checkmark-circle' : i.status === 'FAILED' ? 'close-circle' : 'time'}
                size={20}
                color={i.status === 'DONE' ? colors.green : i.status === 'FAILED' ? colors.danger : colors.gold}
              />
              <Text style={st.file} numberOfLines={1}>
                {i.fileName}
              </Text>
            </View>
            <Text style={st.line}>
              स्थिती: {STATUS[i.status]} {i.status === 'PROCESSING' && i.pagesTotal ? `(${i.pagesDone}/${i.pagesTotal} पानं)` : i.status === 'PROCESSING' ? `(${i.pagesDone} पानं)` : ''}
            </Text>
            {i.status === 'DONE' && (
              <>
                <Text style={st.line}>
                  भाग {i.partNo} · {i.village ?? ''} · {i.votersFound} मतदार (नवीन {i.votersNew}, अपडेट {i.votersUpdated})
                </Text>
                {i.needsReview > 0 && (
                  <Text style={[st.line, { color: colors.danger }]} onPress={() => router.push({ pathname: '/search', params: { needsReview: 'true' } })}>
                    {i.needsReview} नोंदी तपासायच्या आहेत →
                  </Text>
                )}
              </>
            )}
            {i.status === 'FAILED' && <Text style={[st.line, { color: colors.danger }]}>{i.message}</Text>}
            <Text style={st.meta}>
              {i.uploadedBy} · {new Date(i.createdAt).toLocaleString('en-IN', { dateStyle: 'short', timeStyle: 'short' })}
            </Text>
          </Card>
        ))}
      </ScrollView>
    </View>
  );
}

const st = StyleSheet.create({
  file: { marginLeft: 8, fontWeight: '700', color: colors.text, flex: 1 },
  line: { color: colors.text, marginTop: 4 },
  meta: { color: colors.muted, fontSize: 12, marginTop: 6 },
});
