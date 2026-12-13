# depot-textile-caisse

The register application of depot-textile, the point-of-sale and stock management software built
first for clothing shops in Algeria.

It is the screen the cashier works on: log in with a PIN, open the register, scan the articles,
take the payment, close the register in the evening. It talks to the depot-textile server that
runs inside the shop, so the register keeps selling when the internet connection is down.

## What works today

- Logging in with a username and a PIN.
- Choosing the register, seeing whether it is open, and opening it with its cash float.
- The sale screen: scanning articles, changing quantities, removing a line, taking the payment in
  cash, by card or both, with the change to give back, and abandoning a sale.
- Putting cash in and taking cash out, with a reason.
- Closing the register with the cash counted, and reading the difference with what was expected.

## What comes next

- Putting a sale on hold to serve another customer.
- Receipt printing and the cash drawer.
- An installer for the registers.
