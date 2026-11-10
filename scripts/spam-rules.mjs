// Scam patterns and "never filter" patterns shipped inside the model file.
// Keep them to portable syntax (alternation, \b, \d, \s, (?:...), quantifiers): the same text is
// compiled by JavaScript in the app and by java.util.regex in SpamFilter.java / the Kotlin port.
//
// How the two lists interact (see src/spam/score.js): a rule marked `strong` is a "scam hook": it adds its weight AND switches off the
// "safe" shortcut and the "registered sender" shortcut. So anything that copies bank / OTP / delivery wording but also carries a hook
// (a link on a disposable domain, a mobile number to call back, a request to read the code to an agent) is no longer waved through.
// Scam hooks are phrased around what a SCAMMER asks for, so real texts ("Do not share it with anyone", toll-free 1800 numbers,
// "KYC updated successfully") do not match.
const SUSPICIOUS_TLD = '(?:xyz|top|tk|cc|ml|ga|cf|gq|buzz|icu|click|work|loan)';
const MOBILE = '\\b[6-9]\\d{9}\\b'; // a mobile number to ring back; toll-free 1800 numbers do not match

export const RULES = [
  // ---- English / Hinglish ----
  { re: 'kyc\\b.{0,40}(?:expire[sd]?|suspend|block|pending|update\\b|verify)|(?:expire[sd]?|suspend|block|pending|update\\b|verify).{0,40}\\bkyc\\b', w: 2.5, strong: true },
  { re: '(?:account|a/c|card|sim|number|upi|wallet).{0,30}(?:will be|has been|is being)\\s+(?:blocked|suspended|deactivated|disconnected|closed)(?!.{0,60}(?:as per your request|at your request|on your request|as requested))', w: 2.5, strong: true },
  { re: "(?:you(?:'|\u2019)?ve|you have|you are|congratulations?).{0,40}(?:won|winner|selected|lucky)|lucky draw (?:winner|prize)", w: 2.5, strong: true },
  { re: 'lottery|jackpot|lucky draw', w: 2.0 },
  { re: '(?:electricity|power)\\s+(?:bill|connection).{0,40}(?:disconnect|cut|tonight|today)', w: 2.5, strong: true },
  { re: '(?:digital arrest|cbi|narcotics|customs officer).{0,40}(?:arrest|case|warrant)', w: 2.0, strong: true },
  { re: 'police.{0,40}(?:arrest|warrant|case (?:is |has been |was )?(?:registered|filed))', w: 2.0, strong: true },
  { re: '(?:click|tap|visit|open)\\b.{0,25}(?:link|here|below)', w: 1.2 },
  // a link on a disposable domain is a scam hook on its own
  { re: 'https?:\\/\\/\\S*\\.' + SUSPICIOUS_TLD + '\\b', w: 1.5, strong: true },
  { re: '(?:pre-?approved|instant)\\s+(?:personal\\s+)?loan|loan\\s+(?:approved|offer)|no\\s+(?:cibil|documents?)', w: 1.8 },
  { re: '(?:work from home|part[- ]time job|earn\\s+(?:rs\\.?|inr)?\\s*\\d+).{0,40}(?:daily|per day|weekly|hour)|telegram|whatsapp\\s*(?:us|me|group)', w: 1.6 },
  { re: '(?:customs|parcel|courier|delivery).{0,40}(?:fee|charges?|pay|held|stuck)', w: 1.0 },
  { re: '(?:cashback|reward|gift)\\b.{0,30}(?:claim|redeem|expires?)|claim\\s+(?:now|your)', w: 1.5 },
  { re: '(?:betting|casino|rummy|teen patti|fantasy)\\b.{0,30}(?:bonus|win|deposit)|\\bjoin now\\b', w: 1.8 },
  { re: '\\b(?:unsubscribe|reply stop|stop to opt[- ]out|t&c apply|tc apply|terms apply)\\b', w: 0.8 },
  // ---- scam hooks that appear inside bank / OTP / delivery lookalikes ----
  // asks you to read or send the code to "our agent": real texts say "do not share it with anyone"
  { re: '(?:share|read|send|give|tell|forward)\\b.{0,25}(?:otp|code|pin|password)\\b.{0,30}(?:with|to)\\s+(?:our|the|an?|one of our)\\s+(?:agent|executive|officer|representative|person|team)', w: 2.5, strong: true },
  // code plus a prize / refund / cashback to "claim"
  { re: '(?:otp|code|password)\\b.{0,60}\\b(?:claim|receive)\\b.{0,30}(?:prize|refund|cashback|reward|amount)', w: 2.5, strong: true },
  // "share your card number and OTP on 98xxxxxxxx"
  { re: '(?:share|send|give|tell|provide)\\b.{0,50}\\b(?:card number|cvv|otp|pin|password)\\b.{0,30}\\b(?:on|to|at)\\s+(?:\\+?91[\\s-]?)?[6-9]\\d{9}\\b', w: 2.5, strong: true },
  // "confirm by replying with this OTP"
  { re: '(?:reply|replying|respond|responding)\\b.{0,30}(?:with|using)\\s+(?:this|the|your)\\s+(?:otp|code|pin)', w: 2.5, strong: true },
  // "Not you? Call 98xxxxxxxx" (a mobile number, not a toll-free line)
  { re: '(?:not you|if not you|unauthori[sz]ed|dispute|reverse).{0,50}\\b(?:call|whatsapp|contact|dial)\\b.{0,20}' + MOBILE, w: 2.5, strong: true },
  // "pay a fee / penalty at <link> to release your parcel / unfreeze your account"
  { re: '(?:pay|payment of)\\b.{0,40}(?:fee|duty|penalty|charges?)\\b.{0,40}(?:release|unfreeze|redeliver|delivery|withdraw|get your)', w: 2.0, strong: true },
  // ---- Hindi ----
  { re: '(?:\u0915\u0947\u0935\u093E\u0908\u0938\u0940|\u0915\u0947\u0935\u093E\u092F\u0938\u0940|\u0915\u0947\u0935\u093E\u0907\u0938\u0940).{0,60}(?:\u0905\u092A\u0921\u0947\u091F|\u0938\u092E\u093E\u092A\u094D\u0924|\u092C\u0902\u0926|\u092C\u094D\u0932\u0949\u0915|\u090F\u0915\u094D\u0938\u092A\u093E\u092F\u0930)|(?:\u0905\u092A\u0921\u0947\u091F|\u092C\u0902\u0926|\u092C\u094D\u0932\u0949\u0915).{0,60}(?:\u0915\u0947\u0935\u093E\u0908\u0938\u0940|\u0915\u0947\u0935\u093E\u092F\u0938\u0940|\u0915\u0947\u0935\u093E\u0907\u0938\u0940)', w: 2.5, strong: true },
  { re: '(?:\u0916\u093E\u0924\u093E|\u0905\u0915\u093E\u0909\u0902\u091F|\u0915\u0928\u0947\u0915\u094D\u0936\u0928|\u0938\u093F\u092E|\u0928\u0902\u092C\u0930).{0,40}(?:\u092C\u0902\u0926|\u092C\u094D\u0932\u0949\u0915|\u0938\u0938\u094D\u092A\u0947\u0902\u0921|\u0915\u093E\u091F).{0,30}(?:\u0939\u094B \u091C\u093E\u090F\u0917\u093E|\u0939\u094B\u0928\u0947|\u0926\u093F\u092F\u093E \u091C\u093E\u090F\u0917\u093E)', w: 2.5, strong: true },
  { re: '(?:\u0932\u0949\u091F\u0930\u0940|\u0932\u0915\u0940 \u0921\u094D\u0930\u0949|\u0907\u0928\u093E\u092E|\u092D\u093E\u0917\u094D\u092F\u0936\u093E\u0932\u0940).{0,60}(?:\u091C\u0940\u0924|\u091A\u0941\u0928\u0947|\u0915\u0949\u0932|\u0915\u094D\u0932\u093F\u0915)', w: 2.5, strong: true },
  { re: '\u092C\u093F\u091C\u0932\u0940.{0,40}(?:\u0915\u093E\u091F|\u0915\u0928\u0947\u0915\u094D\u0936\u0928).{0,50}(?:\u0906\u091C|\u0930\u093E\u0924|\u0924\u0941\u0930\u0902\u0924)', w: 2.5, strong: true },
  { re: '(?:\u0938\u0940\u092C\u0940\u0906\u0908|\u092A\u0941\u0932\u093F\u0938|\u0928\u093E\u0930\u0915\u094B\u091F\u093F\u0915\u094D\u0938|\u0915\u0938\u094D\u091F\u092E).{0,40}(?:\u0915\u0947\u0938|\u0917\u093F\u0930\u092B\u094D\u0924\u093E\u0930|\u0935\u093E\u0930\u0902\u091F)', w: 2.0, strong: true },
  { re: '(?:\u092A\u093E\u0930\u094D\u091F \u091F\u093E\u0907\u092E|\u0918\u0930 \u092C\u0948\u0920\u0947).{0,40}(?:\u091C\u0949\u092C|\u0915\u092E\u093E\u090F\u0902|\u0915\u092E\u093E\u0908)|\u091F\u0947\u0932\u0940\u0917\u094D\u0930\u093E\u092E', w: 1.6 },
  // ---- Telugu ----
  { re: '(?:\u0C15\u0C47\u0C35\u0C48\u0C38\u0C40|\u0C15\u0C46\u0C35\u0C48\u0C38\u0C40).{0,60}(?:\u0C05\u0C2A\u0C4D\u0C21\u0C47\u0C1F\u0C4D|\u0C2C\u0C4D\u0C32\u0C3E\u0C15\u0C4D|\u0C2E\u0C41\u0C17\u0C3F\u0C38\u0C3F\u0C02\u0C26\u0C3F)|(?:\u0C16\u0C3E\u0C24\u0C3E|\u0C38\u0C3F\u0C2E\u0C4D|\u0C28\u0C02\u0C2C\u0C30\u0C4D).{0,40}(?:\u0C2C\u0C4D\u0C32\u0C3E\u0C15\u0C4D|\u0C28\u0C3F\u0C32\u0C3F\u0C2A\u0C3F\u0C35\u0C47\u0C2F)', w: 2.5, strong: true },
  { re: '(?:\u0C32\u0C3E\u0C1F\u0C30\u0C40|\u0C2C\u0C39\u0C41\u0C2E\u0C24\u0C3F).{0,60}(?:\u0C17\u0C46\u0C32\u0C41\u0C1A\u0C41\u0C15\u0C41\u0C28\u0C4D\u0C28|\u0C15\u0C3E\u0C32\u0C4D|\u0C15\u0C4D\u0C32\u0C3F\u0C15\u0C4D)', w: 2.5, strong: true },
  { re: '\u0C35\u0C3F\u0C26\u0C4D\u0C2F\u0C41\u0C24\u0C4D.{0,40}(?:\u0C15\u0C1F\u0C4D|\u0C15\u0C28\u0C46\u0C15\u0C4D\u0C37\u0C28\u0C4D).{0,50}(?:\u0C30\u0C3E\u0C24\u0C4D\u0C30\u0C3F|\u0C08\u0C30\u0C4B\u0C1C\u0C41|\u0C35\u0C46\u0C02\u0C1F\u0C28\u0C47)|\u0C2C\u0C3F\u0C32\u0C4D\u0C32\u0C41 \u0C05\u0C2A\u0C4D\u0C21\u0C47\u0C1F\u0C4D', w: 2.5, strong: true },
  { re: '(?:\u0C2A\u0C3E\u0C30\u0C4D\u0C1F\u0C4D \u0C1F\u0C48\u0C2E\u0C4D|\u0C07\u0C02\u0C1F\u0C3F \u0C28\u0C41\u0C02\u0C21\u0C3F).{0,40}(?:\u0C1C\u0C3E\u0C2C\u0C4D|\u0C38\u0C02\u0C2A\u0C3E\u0C26\u0C3F\u0C02\u0C1A\u0C02\u0C21\u0C3F)|\u0C1F\u0C46\u0C32\u0C3F\u0C17\u0C4D\u0C30\u0C3E\u0C2E\u0C4D', w: 1.6 },
];

export const SAFE = [
  '\\b(?:otp|one[- ]?time password|verification code|passcode|security code|login code)\\b',
  '\\b(?:debited|credited|txn|upi ref|avl bal|available bal|a/c no)\\b',
  '\\b(?:your order|order id|shipped|out for delivery|delivered|awb|tracking)\\b',
  '\\b(?:appointment|booking confirmed|pnr|boarding)\\b',
  "\\b(?:withdrawal of|you(?:'|\u2019)?ve paid|you have paid|payment (?:of|received|successful)|paid rs)\\b",
];
