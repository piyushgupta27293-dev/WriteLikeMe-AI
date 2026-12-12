"""Model boundary for a future trained handwriting-generation model.

The current application uses a font-based prototype renderer and does not
pretend that an uploaded page has trained a neural model.
"""


class HandwritingModel:
    def __init__(self):
        self.is_trained = False

    def train(self, _sample_path):
        raise NotImplementedError(
            "Handwriting model training is not implemented. A labeled line/character "
            "dataset and a trained model are required for faithful style reproduction."
        )

    def generate(self, _text, _style_profile=None):
        raise NotImplementedError(
            "Use text_renderer.render_page for the current prototype renderer."
        )
