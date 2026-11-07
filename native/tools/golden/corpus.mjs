// SYNTHETIC test corpus for the Phase 2 golden vectors. Everything here is invented: no real message, name, number or
// account from anyone's phone. Formats imitate what Indian banks / services send so the regexes are exercised.

export const senders = [
  'AX-AXISBK-T', 'AX-AXISBK-S', 'JD-HDFCBK-S', 'VM-SBICRD', 'VM-SBICRD-P', 'JA-ISATHI-G', 'XX-ECIsms-G', 'AB-SHOPPE-P',
  'AB-CD-E', 'AB-C-S', 'ABC-DEFG-S', 'AX-PHONPE', 'JXGOEPDL', 'AXPZZHUT', 'BHMINDTR', 'HDFCBK', 'ab-cd-t', 'Ab-Shop-p',
  '+919876543210', '919876543210', '9876543210', '+91 98765 43210', '098765-43210', '(022) 1234-5678', '+1 (555) 010-9999',
  '1234567', '123456', '56767', '5676766', '+44 20 7946 0958', '00-11-22-33', 'Mom', 'Dad', 'Ravi Kumar', '', '   ',
  'Unknown', 'AX-', '-AXISBK-S', 'AX-AXISBK-', 'AX-AXISBK-SS', 'A1-B2-S', '12-ABC-T', 'AX-AXISBK-S ', ' AX-AXISBK-S',
  'AX-ABCDEFGHIJKL-S', 'AX-ABCDEFGHIJKLM-S', 'AX-A-S', 'Ünï-cödé-S',
];

const bank = [
  'INR 50.00 debited A/c no. XX0000 07-11-26, 07:52:58 UPI/P2M/000000000001/Shop One Not you? SMS BLOCKUPI Cust ID to 9199000000',
  'INR 38005.00 credited to Axis Bank A/c XX0000 on 05-11-26. Info: NEFT-SYNTHETIC-CO. Avl Bal INR 40000.00',
  'Rs.1,250.00 spent on HDFC Bank Card x0000 at AMAZON on 2026-11-02:10:11:12. Avl limit Rs.50,000.00',
  'Your a/c XX0000 is debited by 500 for UPI txn on 01-01-26. Ref 000000000002',
  'Dear Customer, Rs 2000 has been credited to your account XX0000 by NEFT. Balance Rs 9000',
  'Txn of Rs.499.00 done on Card ending 0000 at SYNTHETIC STORE. If not you call 18000000000',
  'Payment of Rs. 12,000.00 has been received on your SBI Credit Card ending 0000 on 03/11/26. Thank you',
  'Thank you for payment of Rs 5000 towards your ICICI Credit Card XX0000. Available limit Rs 80000',
  'Credit card payment of INR 3400 received. Thank you for banking with us',
  'Your payment of Rs.999 to SYNTHETIC OTT is successful. Paid via UPI',
  'Rs 100 withdrawn from ATM on 04-11-26. Avl Bal Rs 5000',
  'Rs.700 sent from A/c XX0000 to VPA friend@bank on 04-11-26 UPI Ref 000000000003',
  'INR 218.09 debited A/c no. XX0000 04-11-26, 10:00:01 UPI/P2A/000000000004/Synthetic Person Not you? Call 1800',
  'Refund of Rs.350 for order #12345 is credited to your source account',
  'Cash deposited Rs 20,000 at ATM on 02-11-26 in A/c XX0000',
  'Purchase of USD 12.50 on card XX0000 at SYNTHETIC SHOP',
  'Your credit card XX0000 is debited with Rs 800',
  'Your debit card XX0000 has been blocked on request',
  'Dear Customer, your debit card ending 0000 will expire soon',
  'A sum of Rs.5,00,000 has been credited for the deposit',
  'Rs.1200 will be debited from your account on 10-11-26 for EMI',
  'Rs.1200 is due on 10-11-26. Pay now to avoid late fee',
  'Total Amt Due Rs 4500 Min Amt Due Rs 225 for your card ending 0000',
  'Statement for card ending 0000: Rs 4500 spent in October',
  'Balance enquiry: your available balance is Rs 12000',
  'Requested money Rs 500 from you on UPI. Approve in app',
  'If debited Rs 100 for failed txn, refund in 5 days',
  'Your e-mandate for Rs 199 has been initiated on 05-11-26',
  'Your mandate of Rs 299 for SYNTHETIC TV is set up',
  'Rs 150 payment not completed. Please retry',
  'Passbook updated: credited Rs 300',
  '123456 is your OTP for login. Do not share. Rs 100 will not be debited',
  'Your OTP is 987654 for transaction of Rs 2,500.00 at SYNTHETIC SHOP',
  'One time password for txn Rs.500 is 112233',
  'one-time password 445566 to pay INR 800',
  'Verification code 778899 for Rs 10 debited test',
  'debited by 250 for charges',
  'credited with 75 as interest',
  'DEBITED Rs.45 FOR SMS CHARGES',
  'Rs.₹500 paid',
  '₹ 500 debited from wallet',
  '₹500 credited',
  'Rs 5 received from a friend via UPI',
  'You have received Rs.18 cashback from SyntheticPay',
  'Rs.18 cashback credited to your wallet',
  'Spent Rs 99 at STORE using card x0000',
  'Your debit card payment of Rs 600 was declined',
  'Dear Customer, INR 10,000.00 debited from a/c XX0000 towards loan EMI',
  'transaction number 123456 for Rs 400 is successful',
  'Transaction number 123456 for Rs 400 failed',
  'Txn of INR 75 successful',
  'Rs 50 debited via debit card\nA/c XX0000\nAvl bal Rs 900',
  'payment of Rs 10 has been received on your credit card.\nThanks',
  'Payment of Rs 25 is received towards your synthetic bank Credit Card ending 0000',
  'credit card payment',
  'CREDITCARD PAYMENT',
  'Credit  card payment',
  'thank you for payment of rs 1 on your Credit Card',
  'payment of x has been received on your credit card',
  'INR 1.00 DEBITED',
  'INR debited',
  'Rs.debited 5',
  'Ｒｓ 100 debited',
  'Rs\u00a0100 debited',
  'inr100 sent',
  'rs.100 sent',
  'Rs.100\u2028debited',
  'amount debited\u0085 Rs 100',
];

const fd = [
  'Your FD no. X0000 is booked for INR 30000 for 12 months at 7.1% p.a. Maturity 05-11-27',
  'Fixed Deposit of Rs 50,000 has been opened in your name. Rate 7.25%',
  'Your Term Deposit TD 0000 is renewed for Rs 10000',
  'FD booking successful for Rs 25000',
  'FDR created on 03-11-26 for INR 100000',
  'Your fixed deposit has matured. Proceeds credited to A/c XX0000',
  'Your Fixed Deposit is maturing on 10-12-26. Renew now',
  'Your fixed deposit will mature on 10-12-26',
  'FD closed prematurely. Amount credited Rs 20000',
  'Interest credited on your fixed deposit Rs 120',
  'Fixed deposit booking OTP is 123456',
  'Your T.D. is placed for 6 months',
  'T.D.R. established for Rs 5000',
  'FD constituted successfully',
  'Fixed\tdeposit  set up complete',
  'Your Fixed Deposit account is due for renewal',
  'Open a Fixed Deposit today and earn 7.5%',
  'Book your FD now',
  'FDX created',
  'FDR renewed. Rs 5000 credited for interest',
  'F.D. booked for Rs 1000',
  'TDR opened',
  'FD premature closure requested',
  'liquidation of your FD is complete',
  'Your Fixed Deposit was liquidated',
  'The fixed deposit is broken',
];

const services = [
  '123456 is your OTP for SyntheticApp login. Valid 10 min',
  'Your verification code is 5544. Do not share it with anyone',
  'Use 778899 as your security code',
  'Dear Customer, your recharge of Rs 299 is successful. Validity 28 days',
  'Your order #A123 is out for delivery. Track: https://syn.example/track/abc',
  'Thundering with Lightning, Gusty winds(30-40 kmph) likely over the district in the next 3 hours - SYNTHETIC DISASTER AUTHORITY',
  'Want to know number of SIMs in your name? Download the Synthetic Saathi app to check',
  'Hello, your recent transaction in Folio No XXX0000 has been processed',
  'Your purchase trxn in Folio No. 00000000 has been processed. NAV 12.3456',
  'Dear Customer, Yono Lite will be discontinued from 30-11-26. Please switch to the main app',
  'UPI Activated! You have linked your Bank A/c to the synthetic UPI app',
  'Your a/c ending 0000 statement is ready',
  'Appointment confirmed for 05-11-26 at 10:30 AM',
  'Your electricity bill of Rs 1,200 is due on 15-11-26',
  'Dear Customer your package could not be delivered. Reschedule',
  'Your account number 123456 has been updated',
  'Balance is 12345',
  'Welcome to SyntheticTel',
  'Account # 0000 updated',
  'acct 0000 alert',
  'ATM card activated',
  'Card ending 0000 activated',
  'Payment of bill due',
  'Your PIN is 4321',
  'ok',
  '',
];

const promo = [
  'Flat 50% OFF on all orders today! Use code SAVE50. Shop now: https://syn.example/s',
  'Big sale! Save 30% on electronics. Limited time offer. Hurry!',
  'Free shipping on orders above Rs 499. Click here to claim your voucher',
  'Buy 1 get 1 free on pizzas. Offer expires tonight',
  'Congratulations! Here is your Gift Voucher: ABC123XYZ. Exclusive deal for you',
  'Get cashback up to Rs 100 on your next order',
  'Your cart is on DISCOUNT. Prices DROPPED!',
  'Coupon ID: 123 We invite you to our store',
  'Cash back offer: 5% on every spend',
  'Discount coupon for you',
  'Deals of the day',
  'Special promo for you',
  'sale',
  'sale today only',
  'This is not an off-topic message',
  'OFF',
  'save 10 % today',
  'save 10% today',
  'Exclusive Deal',
  'exclusive  deal',
  'Namaste! Our hospital is providing a special health camp this week',
  'Hi Friend, are we meeting today?',
  'Call me when you are free',
];

export const bodies = [...bank, ...fd, ...services, ...promo];

// Deterministic pseudo-random combinations: exercise word boundaries and case differences across the regexes.
let seed = 20261107;
const rnd = () => (seed = (seed * 1103515245 + 12345) & 0x7fffffff) / 0x7fffffff;
const pick = (a) => a[Math.floor(rnd() * a.length)];
const frag = [
  'debited', 'credited', 'Debited', 'CREDITED', 'spent', 'paid', 'sent', 'received', 'refund', 'purchase', 'withdrawn',
  'deposited', 'debit card', 'Debit Card', 'debit', 'debit-', 'debited by 100', 'credited for 20', 'credited with 5',
  'Rs.', 'Rs', 'INR', '₹', 'rs.', 'inr', 'Rs 100', 'INR 2,000.50', '₹99', 'Rs.0', 'rs 1', '12345', '0000',
  'OTP', 'otp', 'one time password', 'one-time password', 'onetimepassword', 'verification code', 'mandate', 'e-mandate',
  'statement', 'passbook', 'is due', 'due on', 'will be debited', 'if debited', 'not completed', 'balance enquiry',
  'fixed deposit', 'Fixed  Deposit', 'term deposit', 'FD', 'F.D.', 'FDR', 'TD', 'T.D.R.', 'booked', 'opened', 'renewed',
  'created', 'placed', 'set up', 'established', 'matured', 'closed', 'broken', 'liquidated', 'proceeds', 'will mature',
  'is maturing', 'due for', 'premature', 'interest credited', 'interest has been credited',
  'payment of', 'credit card', 'credit  card', 'creditcard payment', 'has been received on your', 'is received towards your',
  'thank you for payment', 'txn of', 'transaction number 77 for', 'on your', 'towards your', 'A/c XX0000', 'UPI',
  'sale', 'offer', 'cashback', 'cash back', 'coupon', 'discount', 'deal', 'voucher', 'hurry', 'shop now', 'free shipping',
  'buy 1 get 1', 'save 20%', 'limited time', 'account #', 'balance', 'atm', 'card ending', 'charged', 'transferred', '\n', '  ', '.', ',',
];
export const fuzzBodies = [];
for (let i = 0; i < 700; i++) {
  const n = 1 + Math.floor(rnd() * 7);
  const parts = [];
  for (let k = 0; k < n; k++) parts.push(pick(frag));
  fuzzBodies.push(parts.join(rnd() < 0.8 ? ' ' : ''));
}

// Threads (bodies received in one conversation) for categorizeThread
const T = bank.slice(0, 6);
export const threads = [
  { address: 'AX-AXISBK-S', last: T[0], bodies: T, isContact: false },
  { address: 'AX-AXISBK-S', last: T[0], bodies: [T[0], services[0]], isContact: false },
  { address: 'AX-AXISBK-S', last: T[0], bodies: [T[0], services[1], services[3], services[4]], isContact: false },
  { address: 'AX-AXISBK-S', last: services[3], bodies: [services[3], services[4], services[5]], isContact: false },
  { address: 'AX-AXISBK-S', last: bank[0], bodies: [bank[0], services[3], services[4], services[5], services[6]], isContact: false },
  { address: 'AX-AXISBK-S', last: bank[0], bodies: [bank[0], bank[1], services[3], services[4], services[5], services[6], services[7]], isContact: false },
  { address: 'AX-AXISBK-S', last: bank[0], bodies: [bank[0], bank[1], services[3], services[4], services[5], services[6]], isContact: false },
  { address: 'AX-AXISBK-S', last: bank[0], bodies: [bank[0], bank[1], services[3], services[4], services[5], services[6], services[7], services[8]], isContact: false },
  { address: 'AX-AXISBK-S', last: services[0], bodies: [services[0], services[3], services[4]], isContact: false },
  { address: 'AX-AXISBK-S', last: bank[0], bodies: [bank[0], services[2], services[3], services[4]], isContact: false },
  { address: 'AX-AXISBK-S', last: bank[0], bodies: [bank[0], services[2], services[3], services[4]], isContact: true },
  { address: 'VM-SHOPPE-P', last: bank[0], bodies: T, isContact: false },
  { address: 'VM-SHOPPE-P', last: promo[0], bodies: [promo[0], promo[1], promo[2]], isContact: false },
  { address: 'AX-AXISBK-T', last: services[3], bodies: [services[3], services[4], services[5]], isContact: false },
  { address: 'AX-AXISBK-T', last: services[3], bodies: [], isContact: false },
  { address: '+919876543210', last: bank[0], bodies: T, isContact: false },
  { address: 'Mom', last: promo[0], bodies: [promo[0]], isContact: true },
  { address: 'HDFCBK', last: bank[0], bodies: T, isContact: false },
  { address: 'HDFCBK', last: services[3], bodies: [services[3], services[4], services[5], services[6]], isContact: false },
  { address: 'HDFCBK', last: services[3], bodies: [services[3], services[4], services[5], services[6]], isContact: false },
  { address: 'JD-HDFCBK-S', last: services[3], bodies: [bank[0], services[3], services[4], services[5], services[6], bank[1], services[7], services[8], services[9], services[10]], isContact: false },
  { address: 'JD-HDFCBK-S', last: services[3], bodies: [bank[0], services[3], services[4], services[5], services[6], services[7], services[8], services[9], services[10], services[11]], isContact: false },
];
// extra random threads
for (let i = 0; i < 120; i++) {
  const addr = pick(senders);
  const n = Math.floor(rnd() * 12);
  const bs = [];
  for (let k = 0; k < n; k++) bs.push(pick(rnd() < 0.5 ? bank : rnd() < 0.5 ? services : [...promo, ...fuzzBodies.slice(0, 40)]));
  threads.push({ address: addr, last: bs.length ? bs[bs.length - 1] : pick(bodies), bodies: bs, isContact: rnd() < 0.1 });
}

// Contacts (synthetic): accents, duplicates, same number in several formats
export const contacts = [
  { id: 'c1', name: 'Ramesh Krishna', phoneNumber: '+919876500001', avatarColor: '', initials: 'RK' },
  { id: 'c2', name: 'Ramesh Krishna', phoneNumber: '9876500001', avatarColor: '', initials: 'RK' },
  { id: 'c3', name: 'Ramesh Krishna', phoneNumber: '+919876500001', avatarColor: '', initials: 'RK' },
  { id: 'c4', name: 'Ramya Rao', phoneNumber: '098765 00002', avatarColor: '', initials: 'RR' },
  { id: 'c5', name: 'Zoë Ångström', phoneNumber: '+44 20 7946 0001', avatarColor: '', initials: 'ZÅ' },
  { id: 'c6', name: 'Ünal Çelik', phoneNumber: '+90 532 000 00 03', avatarColor: '', initials: 'ÜÇ' },
  { id: 'c7', name: 'ravi kumar', phoneNumber: '9876500004', avatarColor: '', initials: 'RK' },
  { id: 'c8', name: 'Ravi Kumar', phoneNumber: '+91 98765 00004', avatarColor: '', initials: 'RK' },
  { id: 'c9', name: 'Dr. Anita Rao', phoneNumber: '5551230005', avatarColor: '', initials: 'AR' },
  { id: 'c10', name: 'Mom', phoneNumber: '+919876500006', avatarColor: '', initials: 'MO' },
  { id: 'c11', name: 'Dad', phoneNumber: '1234567', avatarColor: '', initials: 'DA' },
  { id: 'c12', name: 'Home 22', phoneNumber: '022-12340007', avatarColor: '', initials: 'H2' },
  { id: 'c13', name: '', phoneNumber: '+919876500008', avatarColor: '', initials: '08' },
  { id: 'c14', name: 'Office Desk', phoneNumber: '080 4000 0009', avatarColor: '', initials: 'OD' },
  { id: 'c15', name: 'Krishna Murthy', phoneNumber: '9876500010', avatarColor: '', initials: 'KM' },
  { id: 'c16', name: 'Sri Krishna Stores', phoneNumber: '9876500011', avatarColor: '', initials: 'SK' },
  { id: 'c17', name: 'ÁLVARO Núñez', phoneNumber: '+34 600 000 012', avatarColor: '', initials: 'ÁN' },
  { id: 'c18', name: 'Alvaro Nunez', phoneNumber: '+34 600 000 013', avatarColor: '', initials: 'AN' },
  { id: 'c19', name: 'Çağlar', phoneNumber: '+90 532 000 00 14', avatarColor: '', initials: 'ÇA' },
  { id: 'c20', name: 'bob', phoneNumber: '12345', avatarColor: '', initials: 'BO' },
];
export const contactQueries = [
  '', '  ', 'ram', 'Ramesh', 'ram kri', 'kri', 'krishna', 'r k', 'ravi', 'RAVI KUMAR', 'zoe', 'zoë', 'angstrom', 'ångström', 'unal',
  'celik', 'ÇELİK', 'alvaro', 'ALVARO', 'nunez', 'anita', 'dr', 'mom', 'dad', 'home', '22', 'desk', 'office d', 'xyz', '98765', '9876500001',
  '+919876500001', '+91 98765 00001', '919876500001', '09876500001', '00001', '0001', '01', '1', '12', '123', '1234567', '12345', '234',
  '555', '5551230005', '(555) 123-0005', '022', '022-1234', '+44', '+44 20', '7946', '0000', 'ka', 'k', 'sri k', 'sri', 'murthy krishna',
  '+', '-', '()', '9', 'ab', 'ç', 'caglar', 'çağlar', 'bob', 'BOB 123', 'bob 12345', 'ramya 0', '4000 0009', '080', '08',
];
export const dateQueries = [
  '2025', 'june', 'June 2026', 'hdfc june', '22 oct', '22 october 2026', '22/10/2026', '22-10-26', '2026-10-22', '22/10', '2026/10/22',
  '2026.10.22', '22.10.2026', 'oct 22', 'october 22nd', '22nd oct', '1st jan', 'jan 1st 2025', 'sept', 'sep 2025', 'may', 'may 5',
  'may 2024 axis', 'axis', '', '   ', '31/12', '32/12', '12/13', '0/5', '5/0', '31/04/2026', '29/02/2026', '1/1/99', '1/1/100', '1/1/2100',
  '1/1/1999', '3 march 2025 debit', 'debit 3 march', 'mar 2025', 'march', 'MARCH 2025', 'Jan', 'DEC 31', '31 dec', 'december', '2019', '1899',
  '2101', '12345', '12/2025', '2025/12', 'rs 2025', 'a/c 1234', '07-11-26', '7/11', '11/7', '5 5', '5 may 5', 'may 5 5', 'may 55', 'may 5 2026',
  '5th', '5th may', 'oct 2026 oct 2025', '10/10/2020 and 11/11/2021', 'transaction on 3rd nov', 'sunday', 'jun', 'jul 4', 'aug 15 2026', 'dec',
  'novel', 'mayor', 'decade', 'marching', 'august1', 'august 1st', '1august', 'octobers', '99/99/99',
];
