import { useState, useRef, useCallback, useEffect } from 'react';

function getSpeechRecognitionCtor() {
  if (typeof window === 'undefined') return null;
  return window.SpeechRecognition || window.webkitSpeechRecognition || null;
}

const SPEECH_ERROR_MESSAGES = {
  'not-allowed': 'Microphone permission was denied. Allow microphone access in your browser settings to use voice input.',
  'service-not-allowed': 'Microphone permission was denied. Please enable microphone access and try again.',
  'no-speech': 'No speech was detected. Please try speaking again.',
  'audio-capture': 'No microphone was found on this device.',
  network: 'Speech recognition encountered a network error.',
  aborted: '',
};

export function useVoiceInput({ onTranscript }) {
  const RecognitionCtor = getSpeechRecognitionCtor();
  const isSupported = Boolean(RecognitionCtor);

  const [isRecording, setIsRecording] = useState(false);
  const [interimText, setInterimText] = useState('');
  const [error, setError] = useState('');
  const recognitionRef = useRef(null);
  const onTranscriptRef = useRef(onTranscript);
  onTranscriptRef.current = onTranscript;

  const stop = useCallback(() => {
    if (recognitionRef.current) {
      try {
        recognitionRef.current.stop();
      } catch {
        // Ignore stop calls when recognition is already inactive.
      }
    }
    setInterimText('');
    setIsRecording(false);
  }, []);

  const start = useCallback(() => {
    if (!RecognitionCtor) {
      setError('Voice input is not supported in this browser. Please type your question instead.');
      return;
    }

    setError('');
    setInterimText('');
    if (recognitionRef.current) {
      try {
        recognitionRef.current.abort();
      } catch {
        // Ignore cleanup errors.
      }
    }

    const recognition = new RecognitionCtor();
    recognition.lang = 'en-US';
    recognition.interimResults = true;
    recognition.continuous = true;
    recognition.maxAlternatives = 1;

    recognition.onstart = () => {
      setIsRecording(true);
      setInterimText('');
      setError('');
    };

    recognition.onresult = (event) => {
      let finalized = '';
      let interim = '';
      for (let i = event.resultIndex; i < event.results.length; i++) {
        const result = event.results[i];
        const text = result[0]?.transcript || '';
        if (result.isFinal) {
          finalized += text;
        } else {
          interim += text;
        }
      }
      setInterimText(interim.trim());
      if (finalized.trim() && onTranscriptRef.current) {
        onTranscriptRef.current(finalized.trim());
      }
    };

    recognition.onerror = (event) => {
      const message =
        event.error in SPEECH_ERROR_MESSAGES
          ? SPEECH_ERROR_MESSAGES[event.error]
          : 'Voice recognition encountered an error. You can continue typing.';
      if (message) {
        setError(message);
      }
      setInterimText('');
      setIsRecording(false);
    };

    recognition.onend = () => {
      setInterimText('');
      setIsRecording(false);
      recognitionRef.current = null;
    };

    recognitionRef.current = recognition;
    try {
      recognition.start();
    } catch {
      setError('Could not start voice recognition. Please try again.');
      setInterimText('');
      setIsRecording(false);
    }
  }, [RecognitionCtor]);

  useEffect(() => {
    return () => {
      if (recognitionRef.current) {
        try {
          recognitionRef.current.abort();
        } catch {
          // Ignore unmount cleanup errors.
        }
      }
    };
  }, []);

  return {
    isSupported,
    isRecording,
    interimText,
    error,
    clearError: () => setError(''),
    start,
    stop,
  };
}
