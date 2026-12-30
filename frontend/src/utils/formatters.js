const RESPONSE_TYPE_LABELS = {
  CONCEPTUAL: 'Concept',
  DSA_PROBLEM: 'DSA Problem',
  DEBUGGING: 'Debugging',
  HINT_GUIDANCE: 'Hints',
  COMPLEXITY_ANALYSIS: 'Complexity',
  JAVA_QUESTION: 'Java',
  FOLLOW_UP: 'Follow-up',
  GENERAL_DSA: 'DSA',
  CLARIFICATION: 'Clarification',
};

export function formatResponseTypeLabel(type) {
  return RESPONSE_TYPE_LABELS[type] || 'Tutor Response';
}

export function structuredResponseToMarkdown(response) {
  if (!response) return '';
  const parts = [];

  if (response.topic) {
    parts.push(`## ${response.topic}`);
  }
  if (response.directAnswer) {
    parts.push(response.directAnswer);
  }
  if (response.definition) {
    parts.push(`### Definition\n${response.definition}`);
  }
  if (response.purpose) {
    parts.push(`### Why It Is Needed\n${response.purpose}`);
  }
  if (response.explanation) {
    parts.push(`### Explanation\n${response.explanation}`);
  }
  if (Array.isArray(response.approaches) && response.approaches.length > 0) {
    parts.push('### Approaches');
    response.approaches.forEach((approach) => {
      if (approach.name) parts.push(`#### ${approach.name}`);
      if (approach.explanation) parts.push(approach.explanation);
      if (approach.javaCode) parts.push(`\`\`\`java\n${approach.javaCode}\n\`\`\``);
      const complexity = [];
      if (approach.timeComplexity) complexity.push(`Time: \`${approach.timeComplexity}\``);
      if (approach.spaceComplexity) complexity.push(`Space: \`${approach.spaceComplexity}\``);
      if (complexity.length) parts.push(complexity.join(' | '));
    });
  }
  if (Array.isArray(response.dryRun) && response.dryRun.length > 0) {
    parts.push(`### Step-by-Step Dry Run\n${response.dryRun.map((s, i) => `${i + 1}. ${s}`).join('\n')}`);
  }
  if (response.javaCode) {
    parts.push(`### Java Code\n\`\`\`java\n${response.javaCode}\n\`\`\``);
  }
  if (response.timeComplexity || response.spaceComplexity) {
    const lines = [];
    if (response.timeComplexity) lines.push(`- **Time Complexity:** \`${response.timeComplexity}\``);
    if (response.spaceComplexity) lines.push(`- **Space Complexity:** \`${response.spaceComplexity}\``);
    parts.push(`### Complexity\n${lines.join('\n')}`);
  }
  if (Array.isArray(response.edgeCases) && response.edgeCases.length > 0) {
    parts.push(`### Edge Cases\n${response.edgeCases.map((e) => `- ${e}`).join('\n')}`);
  }
  if (Array.isArray(response.hints) && response.hints.length > 0) {
    parts.push(`### Hints\n${response.hints.map((h, i) => `${i + 1}. ${h}`).join('\n')}`);
  }
  if (Array.isArray(response.practiceQuestions) && response.practiceQuestions.length > 0) {
    parts.push(`### Practice Problems\n${response.practiceQuestions.map((q, i) => `${i + 1}. ${q}`).join('\n')}`);
  }

  return parts.join('\n\n');
}
