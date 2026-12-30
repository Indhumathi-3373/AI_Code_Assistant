import { Code2 } from 'lucide-react';

const STARTER_PROMPTS = [
  {
    label: 'Concept',
    prompt: 'What is a HashMap in Java and how does it work internally?',
  },
  {
    label: 'DSA Problem',
    prompt: 'Walk me through Two Sum with brute-force and optimized Java solutions.',
  },
  {
    label: 'Hints Only',
    prompt: 'I am stuck on Longest Substring Without Repeating Characters. Give me hints only.',
  },
  {
    label: 'Debug Java',
    prompt: 'Debug my binary search loop: int mid = (left + right) / 2; while (left < right) { if (nums[mid] == target) return mid; }',
  },
];

export default function WelcomeScreen({ onPickPrompt, username }) {
  return (
    <div className="welcome">
      <span className="welcome-badge">
        <Code2 size={14} />
        Java DSA Tutor
      </span>
      <h1>Welcome{username ? `, ${username}` : ''}</h1>
      <p>
        Ask about DSA concepts, walk through problems from brute force to optimal,
        request progressive hints, or paste Java code to debug.
      </p>

      <div className="starter-grid">
        {STARTER_PROMPTS.map((item) => (
          <button
            key={item.label}
            type="button"
            className="starter-card"
            onClick={() => onPickPrompt(item.prompt)}
          >
            <span className="starter-card-label">{item.label}</span>
            <span className="starter-card-prompt">{item.prompt}</span>
          </button>
        ))}
      </div>
    </div>
  );
}
