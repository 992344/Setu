import Ionicons from '@expo/vector-icons/Ionicons';
import React, { useEffect, useRef, useState } from 'react';
import { ActivityIndicator, FlatList, KeyboardAvoidingView, Platform, Pressable, StyleSheet, Text, TextInput, View } from 'react-native';
import { api } from '../../api';
import { ChatText } from '../../components/ChatText';
import { Header } from '../../components/Header';
import { getItem, removeItem, setItem } from '../../storage';
import { speak, stopSpeaking, useVoiceInput } from '../../voice';
import { colors, radius } from '../../theme';

type Msg = { id: string; role: 'user' | 'bot' | 'error'; text: string };

const SUGGESTIONS = [
  'दीपक गायकवाड चं कुटुंब दाखव',
  'एकूण किती मतदार आहेत? किती पुरुष, किती स्त्रिया?',
  'कदम गल्लीत कोणत्या आडनावाचे सर्वात जास्त लोक आहेत?',
  'कोणाची कामं अजून बाकी आहेत?',
  'घर 863 मध्ये कोण कोण राहतं?',
  'सुनीता माने यांना ग्रीन करा',
];

const STORE = 'setu.chat';

export default function Assistant() {
  const [msgs, setMsgs] = useState<Msg[]>([]);
  const [history, setHistory] = useState<unknown>(null);
  const [text, setText] = useState('');
  const [busy, setBusy] = useState(false);
  const list = useRef<FlatList<Msg>>(null);
  const [speaking, setSpeaking] = useState<string | null>(null);
  const voice = useVoiceInput(setText, (t) => send(t));

  useEffect(() => () => stopSpeaking(), []);

  const toggleSpeak = (m: Msg) => {
    if (speaking === m.id) {
      stopSpeaking();
      setSpeaking(null);
      return;
    }
    setSpeaking(m.id);
    speak(m.text, () => setSpeaking((cur) => (cur === m.id ? null : cur)));
  };

  useEffect(() => {
    getItem(STORE).then((s) => {
      if (!s) return;
      try {
        const d = JSON.parse(s);
        setMsgs(d.msgs ?? []);
        setHistory(d.history ?? null);
      } catch {
        // ignore broken cache
      }
    });
  }, []);

  useEffect(() => {
    setItem(STORE, JSON.stringify({ msgs: msgs.slice(-60), history })).catch(() => {});
  }, [msgs, history]);

  const send = async (message: string) => {
    const m = message.trim();
    if (!m || busy) return;
    setText('');
    setMsgs((x) => [...x, { id: `${Date.now()}u`, role: 'user', text: m }]);
    setBusy(true);
    try {
      const r = await api.chat(m, history);
      setHistory(r.history);
      const note = r.changedVoterIds.length ? `\n\n✓ ${r.changedVoterIds.length} मतदाराची माहिती सेव्ह झाली.` : '';
      setMsgs((x) => [...x, { id: `${Date.now()}b`, role: 'bot', text: (r.reply || '…') + note }]);
    } catch (e: any) {
      setMsgs((x) => [...x, { id: `${Date.now()}e`, role: 'error', text: e.message }]);
    } finally {
      setBusy(false);
    }
  };

  const clear = async () => {
    setMsgs([]);
    setHistory(null);
    await removeItem(STORE);
  };

  return (
    <KeyboardAvoidingView style={{ flex: 1 }} behavior={Platform.OS === 'ios' ? 'padding' : undefined} keyboardVerticalOffset={0}>
      <Header
        title="AI सहाय्यक"
        subtitle="मराठीत विचारा · माहिती पाहा किंवा बदला"
        right={
          msgs.length ? (
            <Pressable onPress={clear} hitSlop={10}>
              <Ionicons name="refresh" size={22} color="#fff" />
            </Pressable>
          ) : undefined
        }
      />
      <FlatList
        ref={list}
        data={msgs}
        keyExtractor={(m) => m.id}
        contentContainerStyle={{ padding: 16, paddingBottom: 8, flexGrow: 1 }}
        onContentSizeChange={() => list.current?.scrollToEnd({ animated: true })}
        ListEmptyComponent={
          <View>
            <View style={st.intro}>
              <Ionicons name="sparkles" size={28} color={colors.gold} />
              <Text style={st.introText}>
                नमस्कार! मी सेतू सहाय्यक. मतदार शोधणे, कुटुंब, पत्ता, संख्या, बाकी कामं विचारा. "ग्रीन करा", "मोबाईल सेव्ह करा" असे बदलही मी करू शकतो (आधी तुमची परवानगी घेऊन).
              </Text>
            </View>
            {SUGGESTIONS.map((s) => (
              <Pressable key={s} onPress={() => send(s)} style={st.sugg}>
                <Text style={{ color: colors.navy, fontWeight: '600' }}>{s}</Text>
              </Pressable>
            ))}
          </View>
        }
        renderItem={({ item }) => (
          <View style={[st.bubble, item.role === 'user' ? st.user : item.role === 'error' ? st.err : st.bot]}>
            {item.role === 'bot' ? (
              <>
                <ChatText text={item.text} style={st.msg} />
                <Pressable onPress={() => toggleSpeak(item)} hitSlop={8} style={st.speak}>
                  <Ionicons name={speaking === item.id ? 'stop-circle' : 'volume-high'} size={18} color={colors.teal} />
                  <Text style={st.speakText}>{speaking === item.id ? 'थांबवा' : 'ऐका'}</Text>
                </Pressable>
              </>
            ) : (
              <Text style={[st.msg, item.role === 'user' && { color: '#fff' }, item.role === 'error' && { color: colors.danger }]}>{item.text}</Text>
            )}
          </View>
        )}
        ListFooterComponent={
          busy ? (
            <View style={[st.bubble, st.bot, { flexDirection: 'row', alignItems: 'center' }]}>
              <ActivityIndicator color={colors.teal} />
              <Text style={{ marginLeft: 8, color: colors.muted }}>विचार करतोय…</Text>
            </View>
          ) : undefined
        }
      />
      {voice.listening || voice.error ? (
        <View style={[st.voiceBar, voice.error ? st.voiceErr : null]}>
          {voice.listening ? <Ionicons name="mic" size={18} color={colors.danger} /> : null}
          <Text style={[st.voiceText, voice.error ? { color: colors.danger } : null]}>
            {voice.error ?? 'ऐकतोय… बोलून झालं की थांबा, प्रश्न आपोआप जाईल.'}
          </Text>
          <Pressable onPress={() => (voice.listening ? voice.cancel() : voice.setError(null))} hitSlop={10}>
            <Ionicons name="close" size={20} color={colors.muted} />
          </Pressable>
        </View>
      ) : null}
      <View style={st.inputRow}>
        <Pressable
          onPress={() => (voice.listening ? voice.stop() : voice.start())}
          disabled={busy}
          style={[st.mic, voice.listening && st.micOn, busy && { opacity: 0.4 }]}
          accessibilityLabel="बोलून प्रश्न विचारा"
        >
          <Ionicons name={voice.listening ? 'stop' : 'mic'} size={22} color={voice.listening ? '#fff' : colors.navy} />
        </Pressable>
        <TextInput
          value={text}
          onChangeText={setText}
          placeholder={voice.listening ? 'ऐकतोय…' : 'प्रश्न लिहा किंवा 🎤 दाबून बोला…'}
          placeholderTextColor={colors.muted}
          style={st.input}
          multiline
          maxLength={2000}
        />
        <Pressable onPress={() => send(text)} disabled={busy || !text.trim()} style={[st.send, (busy || !text.trim()) && { opacity: 0.4 }]}>
          <Ionicons name="send" size={20} color="#fff" />
        </Pressable>
      </View>
    </KeyboardAvoidingView>
  );
}

const st = StyleSheet.create({
  intro: { flexDirection: 'row', backgroundColor: colors.navy, borderRadius: radius.lg, padding: 14, marginBottom: 14 },
  introText: { color: '#fff', marginLeft: 10, flex: 1, lineHeight: 20 },
  sugg: { backgroundColor: '#fff', borderWidth: 1, borderColor: colors.border, borderRadius: radius.md, padding: 12, marginBottom: 8 },
  bubble: { maxWidth: '88%', borderRadius: 14, padding: 12, marginBottom: 10 },
  user: { alignSelf: 'flex-end', backgroundColor: colors.navy, borderBottomRightRadius: 4 },
  bot: { alignSelf: 'flex-start', backgroundColor: '#fff', borderWidth: 1, borderColor: colors.border, borderBottomLeftRadius: 4 },
  err: { alignSelf: 'flex-start', backgroundColor: colors.dangerLight },
  msg: { fontSize: 15, lineHeight: 22, color: colors.text },
  inputRow: { flexDirection: 'row', alignItems: 'flex-end', padding: 10, borderTopWidth: 1, borderTopColor: colors.border, backgroundColor: '#fff' },
  input: { flex: 1, maxHeight: 120, backgroundColor: colors.bg, borderRadius: 20, paddingHorizontal: 14, paddingVertical: 10, fontSize: 15.5, color: colors.text },
  mic: { width: 44, height: 44, borderRadius: 22, backgroundColor: colors.bg, borderWidth: 1, borderColor: colors.border, alignItems: 'center', justifyContent: 'center', marginRight: 8 },
  micOn: { backgroundColor: colors.danger, borderColor: colors.danger },
  voiceBar: { flexDirection: 'row', alignItems: 'center', gap: 8, paddingHorizontal: 14, paddingVertical: 8, backgroundColor: '#FFF7E6', borderTopWidth: 1, borderTopColor: colors.border },
  voiceErr: { backgroundColor: colors.dangerLight },
  voiceText: { flex: 1, color: colors.text, fontSize: 13.5 },
  speak: { flexDirection: 'row', alignItems: 'center', alignSelf: 'flex-end', marginTop: 6, gap: 4 },
  speakText: { color: colors.teal, fontWeight: '700', fontSize: 13 },
  send: { width: 44, height: 44, borderRadius: 22, backgroundColor: colors.teal, alignItems: 'center', justifyContent: 'center', marginLeft: 8 },
});
