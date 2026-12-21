const { test, before, after, beforeEach } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require('@firebase/rules-unit-testing');

const PROJECT_ID = 'demo-mufakkirati';
const DB_ID = 'ai-studio-android-englishm-7b2fa2d5-93b7-44c8-bf25-8a4806916736';
const HOST = '127.0.0.1';
const PORT = 8085;

let testEnv;

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
}

function futureDate() {
  return new Date(Date.now() + 24 * 60 * 60 * 1000);
}

function validTask(uid, overrides = {}) {
  return {
    userId: uid,
    title: 'شراء مستلزمات المنزل',
    priority: 'HIGH',
    completed: false,
    createdAt: pastDate(5000),
    updatedAt: pastDate(2000),
    ...overrides,
  };
}

function validExpense(uid, overrides = {}) {
  return {
    userId: uid,
    amount: 45.5,
    category: 'food',
    date: '2026-12-21',
    note: 'غداء عمل',
    createdAt: pastDate(5000),
    updatedAt: pastDate(2000),
    ...overrides,
  };
}

before(async () => {
  const rules = fs.readFileSync(path.join(__dirname, 'firestore.rules'), 'utf8');
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      host: HOST,
      port: PORT,
      databaseId: DB_ID,
      rules,
    },
  });
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

test('unauthenticated users cannot access tasks, expenses, or arbitrary paths', async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection('users/alice/tasks').get());
  await assertFails(unauth.doc('users/alice/tasks/t1').get());
  await assertFails(unauth.doc('users/alice/tasks/t1').set(validTask('alice')));
  await assertFails(unauth.collection('users/alice/expenses').get());
  await assertFails(unauth.doc('users/alice/expenses/e1').set(validExpense('alice')));
  await assertFails(unauth.doc('users/alice').get());
  await assertFails(unauth.doc('public/readme').set({ x: 1 }));
});

test('owner can create, get, list, update, and delete own tasks', async () => {
  const alice = testEnv.authenticatedContext('alice').firestore();
  const ref = alice.doc('users/alice/tasks/task_1');
  const created = validTask('alice');

  await assertSucceeds(ref.set(created));
  await assertSucceeds(ref.get());
  await assertSucceeds(alice.collection('users/alice/tasks').get());

  // Partial update matching repository toggle/edit behavior
  await assertSucceeds(
    ref.update({
      title: 'شراء مستلزمات المنزل والأدوية',
      priority: 'MEDIUM',
      completed: true,
      updatedAt: pastDate(500),
    })
  );

  await assertSucceeds(ref.delete());
});

test('owner can create, get, list, update (including optional note removal), and delete own expenses', async () => {
  const alice = testEnv.authenticatedContext('alice').firestore();
  const ref = alice.doc('users/alice/expenses/exp_1');

  await assertSucceeds(ref.set(validExpense('alice')));
  await assertSucceeds(ref.get());
  await assertSucceeds(alice.collection('users/alice/expenses').get());

  // Create without optional note
  await assertSucceeds(
    alice.doc('users/alice/expenses/exp_2').set({
      userId: 'alice',
      amount: 120,
      category: 'bills',
      date: '2026-12-21',
      createdAt: pastDate(5000),
      updatedAt: pastDate(2000),
    })
  );

  // Full update removing optional note while keeping immutable createdAt & userId
  const snap = await ref.get();
  await assertSucceeds(
    ref.set({
      userId: 'alice',
      amount: 60,
      category: 'shopping',
      date: '2026-12-20',
      createdAt: snap.data().createdAt,
      updatedAt: pastDate(500),
    })
  );

  await assertSucceeds(ref.delete());
});

test('cross-user isolation denies bob from reading or writing alice records', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.doc('users/alice/tasks/t1').set(validTask('alice'));
    await adminDb.doc('users/alice/expenses/e1').set(validExpense('alice'));
  });

  const bob = testEnv.authenticatedContext('bob').firestore();
  await assertFails(bob.doc('users/alice/tasks/t1').get());
  await assertFails(bob.collection('users/alice/tasks').get());
  await assertFails(bob.doc('users/alice/tasks/t2').set(validTask('bob')));
  await assertFails(bob.doc('users/alice/tasks/t2').set(validTask('alice')));
  await assertFails(bob.doc('users/alice/tasks/t1').update({ completed: true, updatedAt: pastDate(100) }));
  await assertFails(bob.doc('users/alice/tasks/t1').delete());

  await assertFails(bob.doc('users/alice/expenses/e1').get());
  await assertFails(bob.collection('users/alice/expenses').get());
  await assertFails(bob.doc('users/alice/expenses/e2').set(validExpense('bob')));
  await assertFails(bob.doc('users/alice/expenses/e1').update({ amount: 1, updatedAt: pastDate(100) }));
  await assertFails(bob.doc('users/alice/expenses/e1').delete());
});

test('validation rejects bad payloads, extra keys, @DocumentId id key, and future timestamps', async () => {
  const alice = testEnv.authenticatedContext('alice').firestore();

  // Forbidden id field
  await assertFails(
    alice.doc('users/alice/tasks/bad_id_field').set(validTask('alice', { id: 'bad_id_field' }))
  );
  // Extra unknown field
  await assertFails(
    alice.doc('users/alice/tasks/bad_extra').set(validTask('alice', { extra: 'nope' }))
  );
  // Blank title
  await assertFails(
    alice.doc('users/alice/tasks/bad_title').set(validTask('alice', { title: '   ' }))
  );
  // Oversized title
  await assertFails(
    alice.doc('users/alice/tasks/big_title').set(validTask('alice', { title: 'أ'.repeat(161) }))
  );
  // Invalid priority
  await assertFails(
    alice.doc('users/alice/tasks/bad_prio').set(validTask('alice', { priority: 'URGENT' }))
  );
  // Future createdAt
  await assertFails(
    alice.doc('users/alice/tasks/future_ts').set(validTask('alice', { createdAt: futureDate() }))
  );
  // Expense negative/zero amount
  await assertFails(
    alice.doc('users/alice/expenses/zero_amt').set(validExpense('alice', { amount: 0 }))
  );
  // Expense bad category
  await assertFails(
    alice.doc('users/alice/expenses/bad_cat').set(validExpense('alice', { category: 'crypto' }))
  );
  // Expense bad date format
  await assertFails(
    alice.doc('users/alice/expenses/bad_date').set(validExpense('alice', { date: '21-12-2026' }))
  );
  // Expense oversized note
  await assertFails(
    alice.doc('users/alice/expenses/big_note').set(validExpense('alice', { note: 'م'.repeat(241) }))
  );
  // Invalid doc ID
  await assertFails(
    alice.doc('users/alice/tasks/bad id!').set(validTask('alice'))
  );
});

test('immutable fields userId and createdAt cannot be changed on update', async () => {
  const alice = testEnv.authenticatedContext('alice').firestore();
  const ref = alice.doc('users/alice/tasks/t_imm');
  await assertSucceeds(ref.set(validTask('alice')));

  await assertFails(
    ref.update({ userId: 'bob', updatedAt: pastDate(200) })
  );
  await assertFails(
    ref.update({ createdAt: pastDate(10000), updatedAt: pastDate(200) })
  );
});
