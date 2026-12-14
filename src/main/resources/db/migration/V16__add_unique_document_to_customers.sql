-- A person (CPF) can only be registered once. The document is now stored as digits only (see the
-- Document value object), so punctuated CPFs already stored are converted first: otherwise
-- 529.982.247-25 and 52998224725 would not be recognized as the same person.
-- Other old documents are kept as they are, which is why there is no CHECK on the format.
-- If two customers already share a document, this migration fails and changes nothing:
-- which one to keep is a business decision, not something to guess here.

UPDATE customers
SET document = regexp_replace(trim(document), '[.-]', '', 'g')
WHERE trim(document) ~ '^[0-9]{3}\.[0-9]{3}\.[0-9]{3}-[0-9]{2}$';

ALTER TABLE customers ADD CONSTRAINT customers_document_unique UNIQUE (document);
