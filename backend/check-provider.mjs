// Pipe one Secret Manager version into stdin. This preflight makes one genuine model request.
import {readFileSync} from 'node:fs';
import {defineTerm, VocabularyIssue} from './lexicon.mjs';

const key = readFileSync(0, 'utf8').trim();
if (!key) {
  console.error('No provider credential was supplied.');
  process.exit(1);
}
let metered = false;
try {
  const answer = await defineTerm('Stop the cap', {
    openAIKey: key,
    openAIModel: 'gpt-4.1-mini',
    apiKey: '',
    onUsage(provider, model, inputTokens, outputTokens) {
      metered = Number.isSafeInteger(inputTokens) && inputTokens > 0 && Number.isSafeInteger(outputTokens) && outputTokens > 0;
      console.log(JSON.stringify({provider, model, inputTokens, outputTokens}));
    }
  });
  if (!metered || !/lying|lies|dishonest|exaggerat|truth/i.test(answer.meaning)) {
    throw new Error('Unverified metered definition');
  }
  console.log('PASS Metered OpenAI definition: '+answer.meaning);
} catch (error) {
  // Provider payloads and messages can include a portion of a rejected key.
  console.error('FAIL '+(error instanceof VocabularyIssue ? error.code : 'unverified_provider_response'));
  process.exitCode = 1;
}
