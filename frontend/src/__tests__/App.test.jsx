import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor, act, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '../App';

function jsonResponse(data, status = 200) {
  return new Response(JSON.stringify(data), {
    status,
    headers: { 'Content-Type': 'application/json' },
  });
}

function createMockSpeechRecognition() {
  const instances = [];
  class MockSpeechRecognition {
    constructor() {
      this.lang = '';
      this.interimResults = false;
      this.continuous = false;
      this.maxAlternatives = 1;
      this.onstart = null;
      this.onresult = null;
      this.onerror = null;
      this.onend = null;
      instances.push(this);
    }
    start() {
      this.onstart?.();
    }
    stop() {
      this.onend?.();
    }
    abort() {
      this.onend?.();
    }
  }
  return { MockSpeechRecognition, instances };
}

function authedFetchMock(overrides = {}) {
  return vi.fn((url, opts = {}) => {
    if (overrides[url]) {
      return overrides[url](url, opts);
    }
    if (url.endsWith('/auth/refresh')) {
      return Promise.resolve(
        jsonResponse({
          accessToken: 'acc-token',
          expiresInMs: 900000,
          user: { id: 1, username: 'maya', email: 'maya@example.com', createdAt: '2026-12-01T10:00:00Z' },
        })
      );
    }
    if (url.endsWith('/auth/logout')) {
      return Promise.resolve(new Response(null, { status: 204 }));
    }
    if (url.includes('/conversations?')) {
      return Promise.resolve(
        jsonResponse({ items: [], page: 0, size: 20, totalItems: 0, totalPages: 0, hasNext: false })
      );
    }
    return Promise.resolve(jsonResponse({}, 404));
  });
}

describe('CodeMentor AI Frontend', () => {
  beforeEach(() => {
    localStorage.clear();
    document.documentElement.setAttribute('data-theme', 'dark');
    vi.restoreAllMocks();
    delete window.SpeechRecognition;
    delete window.webkitSpeechRecognition;
  });

  it('shows login screen, toggles theme with persistence, and shows invalid login errors', async () => {
    global.fetch = vi.fn((url) => {
      if (url.endsWith('/auth/refresh')) {
        return Promise.resolve(jsonResponse({ message: 'No session' }, 401));
      }
      if (url.endsWith('/auth/login')) {
        return Promise.resolve(jsonResponse({ message: 'Invalid email/username or password.' }, 401));
      }
      return Promise.resolve(jsonResponse({}, 404));
    });
    const user = userEvent.setup();

    render(<App />);

    expect(await screen.findByText('Welcome back')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: /switch to light theme/i }));
    expect(document.documentElement.getAttribute('data-theme')).toBe('light');
    expect(localStorage.getItem('codementor_theme')).toBe('light');

    // Toggle password visibility
    const pwInput = screen.getByLabelText(/^password$/i);
    expect(pwInput).toHaveAttribute('type', 'password');
    await user.click(screen.getByRole('button', { name: /show password/i }));
    expect(pwInput).toHaveAttribute('type', 'text');

    // Invalid login
    await user.type(screen.getByLabelText(/email or username/i), 'wrong@example.com');
    await user.type(pwInput, 'badpassword');
    await user.click(screen.getByRole('button', { name: /^sign in$/i }));
    expect(await screen.findByRole('alert')).toHaveTextContent(/invalid email\/username or password/i);
  });

  it('validates registration form, registers user, opens profile modal, and logs out', async () => {
    global.fetch = vi.fn((url) => {
      if (url.endsWith('/auth/refresh')) {
        return Promise.resolve(jsonResponse({ message: 'No session' }, 401));
      }
      if (url.endsWith('/auth/register')) {
        return Promise.resolve(
          jsonResponse({
            accessToken: 'acc-1',
            expiresInMs: 900000,
            user: { id: 1, username: 'maya', email: 'maya@example.com', createdAt: '2026-12-01T10:00:00Z' },
          }, 201)
        );
      }
      if (url.endsWith('/auth/logout')) {
        return Promise.resolve(new Response(null, { status: 204 }));
      }
      if (url.includes('/conversations?')) {
        return Promise.resolve(
          jsonResponse({ items: [], page: 0, size: 20, totalItems: 0, totalPages: 0, hasNext: false })
        );
      }
      return Promise.resolve(jsonResponse({}, 404));
    });

    const user = userEvent.setup();
    render(<App />);

    await screen.findByText('Welcome back');
    await user.click(screen.getByRole('button', { name: /create account/i }));

    await user.type(screen.getByLabelText(/username/i), 'maya');
    await user.type(screen.getByLabelText(/^email/i), 'maya@example.com');
    await user.type(screen.getByLabelText(/^password$/i), 'StrongPass123!');
    await user.type(screen.getByLabelText(/confirm password/i), 'StrongPass123!');
    await user.click(screen.getByRole('button', { name: /^create account$/i }));

    expect(await screen.findByText(/welcome, maya/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /voice input not supported/i })).toBeDisabled();

    // Profile modal + logout
    await user.click(screen.getByRole('button', { name: /open user profile/i }));
    const profileDialog = screen.getByRole('dialog');
    expect(within(profileDialog).getByText(/codementor ai student/i)).toBeInTheDocument();
    await user.click(within(profileDialog).getByRole('button', { name: /^log out$/i }));
    expect(await screen.findByText('Welcome back')).toBeInTheDocument();
  });

  it('sends a message, renders structured response without empty sections, renames, and deletes', async () => {
    const conv = {
      id: 10,
      title: 'Binary Search',
      createdAt: '2026-12-30T09:00:00Z',
      updatedAt: '2026-12-30T09:00:00Z',
    };
    const structured = {
      responseType: 'CONCEPTUAL',
      topic: 'Binary Search',
      directAnswer: 'Halves the sorted search space each step.',
      definition: 'A divide-and-conquer search algorithm.',
      javaCode: 'int mid = left + (right - left) / 2;',
      timeComplexity: 'O(log n)',
      spaceComplexity: 'O(1)',
      practiceQuestions: ['Search Insert Position', 'First Bad Version', 'Sqrt(x)'],
    };

    global.fetch = vi.fn((url, opts = {}) => {
      if (url.endsWith('/auth/refresh')) {
        return Promise.resolve(
          jsonResponse({
            accessToken: 'acc-2',
            expiresInMs: 900000,
            user: { id: 1, username: 'maya', email: 'maya@example.com' },
          })
        );
      }
      if (url.includes('/conversations?') && (!opts.method || opts.method === 'GET')) {
        return Promise.resolve(
          jsonResponse({ items: [], page: 0, size: 20, totalItems: 0, totalPages: 0, hasNext: false })
        );
      }
      if (url.endsWith('/chat') && opts.method === 'POST') {
        return Promise.resolve(
          jsonResponse({
            conversation: conv,
            userMessage: {
              id: 1,
              conversationId: 10,
              role: 'USER',
              content: 'Explain Binary Search',
              createdAt: '2026-12-30T09:00:01Z',
            },
            assistantMessage: {
              id: 2,
              conversationId: 10,
              role: 'ASSISTANT',
              content: JSON.stringify(structured),
              structuredContent: structured,
              createdAt: '2026-12-30T09:00:02Z',
            },
          })
        );
      }
      if (url.endsWith('/conversations/10') && opts.method === 'PATCH') {
        return Promise.resolve(jsonResponse({ ...conv, title: 'BS Notes' }));
      }
      if (url.endsWith('/conversations/10') && opts.method === 'DELETE') {
        return Promise.resolve(new Response(null, { status: 204 }));
      }
      return Promise.resolve(jsonResponse({}, 404));
    });

    const user = userEvent.setup();
    render(<App />);

    await screen.findByText(/welcome, maya/i);
    await user.type(screen.getByLabelText(/message input/i), 'Explain Binary Search');
    await user.click(screen.getByRole('button', { name: /send message/i }));

    expect(await screen.findByText('Halves the sorted search space each step.')).toBeInTheDocument();
    expect(screen.getByText('Practice Problems')).toBeInTheDocument();
    expect(screen.queryByText('Approaches')).not.toBeInTheDocument();
    expect(screen.queryByText('Step-by-Step Hints')).not.toBeInTheDocument();

    // Copy code and response buttons work
    await user.click(screen.getByRole('button', { name: /copy code/i }));
    expect(await screen.findByText('Copied')).toBeInTheDocument();

    // Rename conversation
    await user.click(screen.getByRole('button', { name: /rename binary search/i }));
    const renameInput = screen.getByLabelText(/rename conversation/i);
    await user.clear(renameInput);
    await user.type(renameInput, 'BS Notes');
    await user.click(screen.getByRole('button', { name: /save name/i }));
    await waitFor(() => {
      expect(screen.getByRole('heading', { name: 'BS Notes' })).toBeInTheDocument();
    });

    // Open delete modal and cancel with Escape
    await user.click(screen.getByRole('button', { name: /delete bs notes/i }));
    expect(screen.getByRole('dialog')).toBeInTheDocument();
    await user.keyboard('{Escape}');
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();

    // Confirm delete
    await user.click(screen.getByRole('button', { name: /delete bs notes/i }));
    await user.click(screen.getByRole('button', { name: /^delete$/i }));
    expect(await screen.findByText(/welcome, maya/i)).toBeInTheDocument();
  });

  it('loads persisted conversation history when switching chats', async () => {
    global.fetch = vi.fn((url) => {
      if (url.endsWith('/auth/refresh')) {
        return Promise.resolve(
          jsonResponse({
            accessToken: 'acc-hist',
            expiresInMs: 900000,
            user: { id: 1, username: 'maya', email: 'maya@example.com' },
          })
        );
      }
      if (url.includes('/conversations?')) {
        return Promise.resolve(
          jsonResponse({
            items: [{ id: 5, title: 'Recursion Basics', createdAt: '2026-12-29T00:00:00Z', updatedAt: '2026-12-29T00:00:00Z' }],
            page: 0,
            size: 20,
            totalItems: 1,
            totalPages: 1,
            hasNext: false,
          })
        );
      }
      if (url.includes('/conversations/5/messages')) {
        return Promise.resolve(
          jsonResponse({
            items: [
              { id: 11, conversationId: 5, role: 'USER', content: 'What is a base case?', createdAt: '2026-12-29T00:00:01Z' },
              {
                id: 12,
                conversationId: 5,
                role: 'ASSISTANT',
                content: '{}',
                structuredContent: {
                  responseType: 'FOLLOW_UP',
                  topic: 'Base Case',
                  directAnswer: 'The stopping condition that ends recursion.',
                },
                createdAt: '2026-12-29T00:00:02Z',
              },
            ],
            page: 0,
            size: 50,
            totalItems: 2,
            totalPages: 1,
            hasNext: false,
          })
        );
      }
      return Promise.resolve(jsonResponse({}, 404));
    });

    const user = userEvent.setup();
    render(<App />);

    await user.click(await screen.findByRole('button', { name: /^recursion basics$/i }));
    expect(await screen.findByText('What is a base case?')).toBeInTheDocument();
    expect(screen.getByText('The stopping condition that ends recursion.')).toBeInTheDocument();
  });

  it('supports voice input with editable transcript without auto-submitting and handles permission denial', async () => {
    const { MockSpeechRecognition, instances } = createMockSpeechRecognition();
    window.SpeechRecognition = MockSpeechRecognition;

    const chatSpy = vi.fn().mockResolvedValue(
      jsonResponse({
        conversation: { id: 9, title: 'HashMap', createdAt: '2026-12-30T09:00:00Z', updatedAt: '2026-12-30T09:00:00Z' },
        userMessage: { id: 1, conversationId: 9, role: 'USER', content: 'Explain HashMap in Java', createdAt: '2026-12-30T09:00:01Z' },
        assistantMessage: {
          id: 2,
          conversationId: 9,
          role: 'ASSISTANT',
          content: '{}',
          structuredContent: { responseType: 'CONCEPTUAL', topic: 'HashMap', directAnswer: 'Key-value hash table.' },
          createdAt: '2026-12-30T09:00:02Z',
        },
      })
    );
    global.fetch = authedFetchMock({ '/api/chat': chatSpy });

    const user = userEvent.setup();
    render(<App />);
    await screen.findByText(/welcome, maya/i);

    await user.click(screen.getByRole('button', { name: /start voice input/i }));
    expect(screen.getByText(/listening/i)).toBeInTheDocument();

    act(() => {
      instances[0].onresult({
        resultIndex: 0,
        results: [
          Object.assign([{ transcript: 'Explain HashMap' }], { isFinal: true }),
        ],
      });
    });

    const input = screen.getByLabelText(/message input/i);
    expect(input).toHaveValue('Explain HashMap');
    // Must NOT auto-submit!
    expect(chatSpy).not.toHaveBeenCalled();

    await user.click(screen.getByRole('button', { name: /stop voice recording/i }));
    await user.type(input, ' in Java');
    await user.click(screen.getByRole('button', { name: /send message/i }));

    expect(chatSpy).toHaveBeenCalledTimes(1);
    expect(await screen.findByText('Key-value hash table.')).toBeInTheDocument();

    // Test permission denied error
    await user.click(screen.getByRole('button', { name: /start voice input/i }));
    act(() => {
      instances[1].onerror({ error: 'not-allowed' });
    });
    expect(await screen.findByRole('alert')).toHaveTextContent(/microphone permission was denied/i);
  });

  it('displays API error banner with retry button when chat request fails', async () => {
    const chatSpy = vi.fn().mockResolvedValue(
      jsonResponse({ message: 'The AI tutor service is not configured yet.' }, 503)
    );
    global.fetch = authedFetchMock({ '/api/chat': chatSpy });

    const user = userEvent.setup();
    render(<App />);

    await screen.findByText(/welcome, maya/i);
    await user.type(screen.getByLabelText(/message input/i), 'What is a Trie?');
    await user.click(screen.getByRole('button', { name: /send message/i }));

    expect(await screen.findByRole('alert')).toHaveTextContent(/not configured yet/i);
    expect(screen.getByLabelText(/message input/i)).toHaveValue('What is a Trie?');
    expect(screen.getByRole('button', { name: /retry/i })).toBeInTheDocument();
  });
});
