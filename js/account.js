import { logIn, signUpContact, signUpIdentity, signUpComplete } from './api.js';
import { onSubmit, leave, homePage } from './common.js';

// ------ SECTION 1: FORMS ----
const STEPS = [
  { form: '.Auth_Box_Login', send: logIn, next: homePage },
  { form: '.Auth_Box_Step_1', send: signUpContact, next: () => 'signup_id.html' },
  { form: '.Auth_Box_Step_2', send: signUpIdentity, next: () => 'signup_password.html' },
  { form: '.Auth_Box_Step_Password', send: signUpComplete, next: () => 'signup_finished.html' },
];

// ------ SECTION 2: SENDING ----
for (const step of STEPS) {
  const form = document.querySelector(step.form);
  if (!form) continue;
  onSubmit(form, async data => {
    let answer;
    try {
      answer = await step.send(data);
    } catch (error) {
      if (error.error === 'signup.errors.incomplete') return leave('signup.html');
      throw error;
    }
    location.href = step.next(answer);
  });
}
