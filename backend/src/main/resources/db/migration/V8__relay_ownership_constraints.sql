ALTER TABLE relay_receipts
    ADD CONSTRAINT relay_receipts_sender_owner_fk FOREIGN KEY (user_id, sender_device_id)
        REFERENCES registered_devices(user_id, id),
    ADD CONSTRAINT relay_receipts_recipient_owner_fk FOREIGN KEY (user_id, recipient_device_id)
        REFERENCES registered_devices(user_id, id);

ALTER TABLE relay_messages
    ADD CONSTRAINT relay_messages_sender_owner_fk FOREIGN KEY (user_id, sender_device_id)
        REFERENCES registered_devices(user_id, id),
    ADD CONSTRAINT relay_messages_recipient_owner_fk FOREIGN KEY (user_id, recipient_device_id)
        REFERENCES registered_devices(user_id, id),
    ADD CONSTRAINT relay_messages_size_check CHECK (length(ciphertext) BETWEEN 22 AND 350000),
    ADD CONSTRAINT relay_messages_nonce_check CHECK (length(nonce) = 16);
